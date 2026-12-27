use crate::ui::draw::{Draw, Rect, Ui};
use ab_glyph::{Font, PxScale, ScaleFont};
use std::borrow::Cow;
use std::collections::HashMap;
use std::sync::Arc;
use std::time::Instant;
use wgpu::{
    BindGroup, BindGroupDescriptor, BindGroupEntry, BindGroupLayout, BindGroupLayoutDescriptor,
    BindGroupLayoutEntry, BindingResource, BindingType, BlendState, Buffer, BufferBindingType,
    BufferDescriptor, BufferUsages, ColorTargetState, ColorWrites, CommandEncoder,
    CommandEncoderDescriptor, Device, DeviceDescriptor, Extent3d, Features, FragmentState,
    Instance, InstanceDescriptor, LoadOp, MemoryHints, MultisampleState, Operations,     PipelineLayoutDescriptor, PresentMode, PrimitiveState, Queue, RenderPassColorAttachment,
    RenderPassDescriptor, RenderPipeline, RenderPipelineDescriptor, RequestAdapterOptions,
    SamplerBindingType, SamplerDescriptor, ShaderModuleDescriptor, ShaderSource, ShaderStages,
    StoreOp, Surface, SurfaceConfiguration, SurfaceError, Texture, TextureAspect,
    TextureDescriptor, TextureDimension, TextureFormat, TextureSampleType, TextureUsages,
    TextureView, TextureViewDescriptor, TextureViewDimension, TexelCopyBufferLayout,
    TexelCopyTextureInfo, VertexAttribute, VertexBufferLayout, VertexState,
};

const OFF_FORMAT: TextureFormat = TextureFormat::Rgba8UnormSrgb;
const ATLAS_SIZE: u32 = 2048;
const INST_SIZE: usize = 80;
const PASS_SIZE: usize = 96;

const ATTRS: [VertexAttribute; 5] = wgpu::vertex_attr_array![
    0 => Float32x4,
    1 => Float32x4,
    2 => Uint32x4,
    3 => Float32x4,
    4 => Float32x4,
];

#[repr(C)]
#[derive(Clone, Copy)]
struct Inst {
    rect: [f32; 4],
    params: [f32; 4],
    colors: [u32; 4],
    clip: [f32; 4],
    extra: [f32; 4],
}

#[derive(Clone, Copy, Default)]
struct PassData {
    dst: [f32; 4],
    uv: [f32; 4],
    clamp_uv: [f32; 4],
    params: [f32; 4],
    tint: [f32; 4],
    misc: [f32; 4],
}

impl PassData {
    fn to_bytes(&self) -> Vec<u8> {
        let mut b = Vec::with_capacity(PASS_SIZE);
        for v in [
            &self.dst,
            &self.uv,
            &self.clamp_uv,
            &self.params,
            &self.tint,
            &self.misc,
        ] {
            for f in v {
                b.extend_from_slice(&f.to_ne_bytes());
            }
        }
        b
    }
}

enum FgOp {
    Insts { start: u32, end: u32 },
    Blur { rect: Rect, radius: f32, tint: u32, corner: f32, fade_bottom: bool },
}

#[derive(Clone, Copy)]
struct GlyphSlot {
    u0: f32,
    v0: f32,
    u1: f32,
    v1: f32,
    off_x: f32,
    off_y: f32,
    w: f32,
    h: f32,
    advance: f32,
}

struct GlyphUpload {
    x: u32,
    y: u32,
    w: u32,
    h: u32,
    data: Vec<u8>,
}

struct GlyphAtlas {
    size: u32,
    pen_x: u32,
    pen_y: u32,
    row_h: u32,
    map: HashMap<(char, u32, u8), GlyphSlot>,
    icons: HashMap<(u16, u32), GlyphSlot>,
    uploads: Vec<GlyphUpload>,
    need_reset: bool,
    reset: bool,
}

impl GlyphAtlas {
    fn new(size: u32) -> Self {
        Self {
            size,
            pen_x: 0,
            pen_y: 0,
            row_h: 0,
            map: HashMap::new(),
            icons: HashMap::new(),
            uploads: Vec::new(),
            need_reset: false,
            reset: false,
        }
    }

    fn begin_frame(&mut self) {
        if self.need_reset {
            self.need_reset = false;
            self.pen_x = 0;
            self.pen_y = 0;
            self.row_h = 0;
            self.map.clear();
            self.icons.clear();
            self.uploads.clear();
            self.reset = true;
        }
    }

    fn alloc(&mut self, w: u32, h: u32) -> Option<(u32, u32)> {
        let need_w = w + 2;
        let need_h = h + 2;
        if need_w > self.size || need_h > self.size {
            return None;
        }
        if self.pen_x + need_w > self.size {
            self.pen_x = 0;
            self.pen_y += self.row_h;
            self.row_h = 0;
        }
        if self.pen_y + need_h > self.size {
            return None;
        }
        let x = self.pen_x;
        let y = self.pen_y;
        self.pen_x += need_w;
        self.row_h = self.row_h.max(need_h);
        Some((x, y))
    }

    fn slot(&mut self, ch: char, size_phys: f32, weight: u8) -> GlyphSlot {
        let key = (ch, (size_phys * 4.0).round().clamp(4.0, 8192.0) as u32, weight.min(2));
        if let Some(s) = self.map.get(&key) {
            return *s;
        }
        let s = key.1 as f32 / 4.0;
        let font = crate::ui::draw::font();
        let sf = font.as_scaled(PxScale::from(s));
        let gid = font.glyph_id(ch);
        let extra_adv = if weight == 2 { 0.045 * s } else if weight == 1 { 0.025 * s } else { 0.0 };
        let advance = sf.h_advance(gid) + extra_adv;
        let mut slot = GlyphSlot {
            u0: 0.0,
            v0: 0.0,
            u1: 0.0,
            v1: 0.0,
            off_x: 0.0,
            off_y: 0.0,
            w: 0.0,
            h: 0.0,
            advance,
        };
        if let Some(og) = font.outline_glyph(gid.with_scale_and_position(PxScale::from(s), ab_glyph::point(0.0, 0.0))) {
            let b = og.px_bounds();
            let raw_w = b.width() as u32;
            let raw_h = b.height() as u32;
            if raw_w > 0 && raw_h > 0 {
                let pad_r = if weight == 2 { 2 } else if weight == 1 { 1 } else { 0 };
                let gwu = raw_w + pad_r;
                let ghu = raw_h + if weight == 2 { 1 } else { 0 };
                if let Some((ax, ay)) = self.alloc(gwu, ghu) {
                    let mut raw = vec![0u8; (raw_w * raw_h) as usize];
                    og.draw(|x, y, c| {
                        if x < raw_w && y < raw_h {
                            raw[(y * raw_w + x) as usize] = (c.clamp(0.0, 1.0) * 255.0 + 0.5) as u8;
                        }
                    });
                    let data = if weight == 0 {
                        raw
                    } else {
                        let mut bold = vec![0u8; (gwu * ghu) as usize];
                        let k1 = if weight == 2 { 0.88f32 } else { 0.55f32 };
                        for y in 0..ghu {
                            for x in 0..gwu {
                                let at = |ix: i32, iy: i32| -> f32 {
                                    if ix >= 0 && iy >= 0 && (ix as u32) < raw_w && (iy as u32) < raw_h {
                                        raw[(iy as u32 * raw_w + ix as u32) as usize] as f32
                                    } else {
                                        0.0
                                    }
                                };
                                let x0 = x as i32;
                                let y0 = y as i32;
                                let mut v = at(x0, y0).max(at(x0 - 1, y0) * k1);
                                if weight == 2 {
                                    v = v.max(at(x0 - 2, y0) * 0.42).max(at(x0, y0 - 1) * 0.30);
                                }
                                bold[(y * gwu + x) as usize] = v.clamp(0.0, 255.0) as u8;
                            }
                        }
                        bold
                    };
                    let px = ax + 1;
                    let py = ay + 1;
                    slot.off_x = b.min.x;
                    slot.off_y = b.min.y;
                    slot.w = gwu as f32;
                    slot.h = ghu as f32;
                    let sz = self.size as f32;
                    slot.u0 = px as f32 / sz;
                    slot.v0 = py as f32 / sz;
                    slot.u1 = (px + gwu) as f32 / sz;
                    slot.v1 = (py + ghu) as f32 / sz;
                    self.uploads.push(GlyphUpload {
                        x: px,
                        y: py,
                        w: gwu,
                        h: ghu,
                        data,
                    });
                } else {
                    self.need_reset = true;
                }
            }
        }
        self.map.insert(key, slot);
        slot
    }

    fn icon_slot(&mut self, icon: crate::ui::icons::Icon, size_phys: f32) -> GlyphSlot {
        let px = (size_phys.round() as u32).clamp(16, 192);
        let key = (icon as u16, px);
        if let Some(s) = self.icons.get(&key) {
            return *s;
        }
        let mut slot = GlyphSlot {
            u0: 0.0,
            v0: 0.0,
            u1: 0.0,
            v1: 0.0,
            off_x: 0.0,
            off_y: 0.0,
            w: 0.0,
            h: 0.0,
            advance: 0.0,
        };
        if let Some((ax, ay)) = self.alloc(px, px) {
            let svg = crate::ui::icon_paths::svg_path(icon);
            let data = crate::ui::vector::rasterize_svg(svg, px);
            let gx = ax + 1;
            let gy = ay + 1;
            let sz = self.size as f32;
            slot.w = px as f32;
            slot.h = px as f32;
            slot.u0 = gx as f32 / sz;
            slot.v0 = gy as f32 / sz;
            slot.u1 = (gx + px) as f32 / sz;
            slot.v1 = (gy + px) as f32 / sz;
            self.uploads.push(GlyphUpload {
                x: gx,
                y: gy,
                w: px,
                h: px,
                data,
            });
        } else {
            self.need_reset = true;
        }
        self.icons.insert(key, slot);
        slot
    }
}

pub struct RenderStats {
    pub frames: u64,
    pub instances: u32,
    pub glyphs: u32,
    pub blurs: u32,
    pub cpu_ms: f32,
}

struct PassSlot {
    buf: Buffer,
    bg: BindGroup,
}

pub struct Renderer {
    device: Device,
    queue: Queue,
    surface: Surface<'static>,
    config: SurfaceConfiguration,
    surface_is_srgb: bool,
    target_w: u32,
    target_h: u32,
    blur_w: u32,
    blur_h: u32,
    scene_view: TextureView,
    fg_view: TextureView,
    blur_a_view: TextureView,
    blur_b_view: TextureView,
    shape_pipeline: RenderPipeline,
    copy_pipeline: RenderPipeline,
    blit_pipeline: RenderPipeline,
    shape_globals_buf: Buffer,
    pglobals_buf: Buffer,
    shape_globals_bg: BindGroup,
    shape_layout: BindGroupLayout,
    tex_layout: BindGroupLayout,
    pass_layout: BindGroupLayout,
    atlas_texture: Texture,
    atlas_view: TextureView,
    atlas_sampler: wgpu::Sampler,
    atlas_bg: BindGroup,
    pass_sampler: wgpu::Sampler,
    pass_src_bg: [BindGroup; 4],
    pass_slots: Vec<PassSlot>,
    inst_buf: Buffer,
    inst_cap: u64,
    atlas: GlyphAtlas,
    pub stats: RenderStats,
}

const SRC_SCENE: usize = 0;
const SRC_FG: usize = 1;
const SRC_BLUR_A: usize = 2;
const SRC_BLUR_B: usize = 3;

impl Renderer {
    pub async fn new(window: Arc<winit::window::Window>) -> Result<Self, String> {
        let size = window.inner_size();
        let target_w = size.width.max(1);
        let target_h = size.height.max(1);
        let instance = Instance::new(&InstanceDescriptor::default());
        let surface = instance
            .create_surface(window)
            .map_err(|e| format!("create_surface: {e}"))?;
        let adapter = instance
            .request_adapter(&RequestAdapterOptions {
                power_preference: wgpu::PowerPreference::HighPerformance,
                compatible_surface: Some(&surface),
                force_fallback_adapter: false,
            })
            .await
            .ok_or_else(|| "no graphics adapter available".to_string())?;
        let (device, queue) = adapter
            .request_device(
                &DeviceDescriptor {
                    label: Some("jidurs"),
                    required_features: Features::empty(),
                    required_limits: wgpu::Limits::downlevel_defaults().using_resolution(adapter.limits()),
                    memory_hints: MemoryHints::Performance,
                },
                None,
            )
            .await
            .map_err(|e| format!("request_device: {e}"))?;
        let caps = surface.get_capabilities(&adapter);
        if caps.formats.is_empty() {
            return Err("surface reports no formats".to_string());
        }
        let format = caps
            .formats
            .iter()
            .copied()
            .find(|f| matches!(f, TextureFormat::Rgba8UnormSrgb | TextureFormat::Bgra8UnormSrgb))
            .unwrap_or(caps.formats[0]);
        let present_mode = if caps.present_modes.contains(&PresentMode::Fifo) {
            PresentMode::Fifo
        } else {
            caps.present_modes[0]
        };
        let mut config = surface
            .get_default_config(&adapter, target_w, target_h)
            .ok_or_else(|| "surface configuration unsupported".to_string())?;
        config.format = format;
        config.present_mode = present_mode;
        config.desired_maximum_frame_latency = 2;
        surface.configure(&device, &config);
        let surface_is_srgb = matches!(format, TextureFormat::Rgba8UnormSrgb | TextureFormat::Bgra8UnormSrgb);

        let inst_shader = device.create_shader_module(ShaderModuleDescriptor {
            label: Some("inst_shader"),
            source: ShaderSource::Wgsl(Cow::Borrowed(INST_WGSL)),
        });
        let quad_shader = device.create_shader_module(ShaderModuleDescriptor {
            label: Some("quad_shader"),
            source: ShaderSource::Wgsl(Cow::Borrowed(QUAD_WGSL)),
        });

        let shape_layout = device.create_bind_group_layout(&BindGroupLayoutDescriptor {
            label: Some("shape_globals_layout"),
            entries: &[BindGroupLayoutEntry {
                binding: 0,
                visibility: ShaderStages::VERTEX_FRAGMENT,
                ty: BindingType::Buffer {
                    ty: BufferBindingType::Uniform,
                    has_dynamic_offset: false,
                    min_binding_size: None,
                },
                count: None,
            }],
        });
        let tex_layout = device.create_bind_group_layout(&BindGroupLayoutDescriptor {
            label: Some("tex_layout"),
            entries: &[
                BindGroupLayoutEntry {
                    binding: 0,
                    visibility: ShaderStages::FRAGMENT,
                    ty: BindingType::Texture {
                        sample_type: TextureSampleType::Float { filterable: true },
                        view_dimension: TextureViewDimension::D2,
                        multisampled: false,
                    },
                    count: None,
                },
                BindGroupLayoutEntry {
                    binding: 1,
                    visibility: ShaderStages::FRAGMENT,
                    ty: BindingType::Sampler(SamplerBindingType::Filtering),
                    count: None,
                },
            ],
        });
        let pass_layout = device.create_bind_group_layout(&BindGroupLayoutDescriptor {
            label: Some("pass_layout"),
            entries: &[
                BindGroupLayoutEntry {
                    binding: 0,
                    visibility: ShaderStages::VERTEX_FRAGMENT,
                    ty: BindingType::Buffer {
                        ty: BufferBindingType::Uniform,
                        has_dynamic_offset: false,
                        min_binding_size: None,
                    },
                    count: None,
                },
                BindGroupLayoutEntry {
                    binding: 1,
                    visibility: ShaderStages::VERTEX_FRAGMENT,
                    ty: BindingType::Buffer {
                        ty: BufferBindingType::Uniform,
                        has_dynamic_offset: false,
                        min_binding_size: None,
                    },
                    count: None,
                },
            ],
        });

        let shape_pl = device.create_pipeline_layout(&PipelineLayoutDescriptor {
            label: Some("shape_pl"),
            bind_group_layouts: &[&shape_layout, &tex_layout],
            push_constant_ranges: &[],
        });
        let quad_pl = device.create_pipeline_layout(&PipelineLayoutDescriptor {
            label: Some("quad_pl"),
            bind_group_layouts: &[&pass_layout, &tex_layout],
            push_constant_ranges: &[],
        });
        let shape_vbl = VertexBufferLayout {
            array_stride: INST_SIZE as u64,
            step_mode: wgpu::VertexStepMode::Instance,
            attributes: &ATTRS,
        };
        let make_shape_pipeline = |target: TextureFormat, label: &str| {
            device.create_render_pipeline(&RenderPipelineDescriptor {
                label: Some(label),
                layout: Some(&shape_pl),
                vertex: VertexState {
                    module: &inst_shader,
                    entry_point: Some("vs_main"),
                    compilation_options: Default::default(),
                    buffers: &[shape_vbl.clone()],
                },
                fragment: Some(FragmentState {
                    module: &inst_shader,
                    entry_point: Some("fs_main"),
                    compilation_options: Default::default(),
                    targets: &[Some(ColorTargetState {
                        format: target,
                        blend: Some(BlendState::ALPHA_BLENDING),
                        write_mask: ColorWrites::ALL,
                    })],
                }),
                primitive: PrimitiveState::default(),
                depth_stencil: None,
                multisample: MultisampleState::default(),
                multiview: None,
                cache: None,
            })
        };
        let make_quad_pipeline = |target: TextureFormat, blend: bool, label: &str| {
            device.create_render_pipeline(&RenderPipelineDescriptor {
                label: Some(label),
                layout: Some(&quad_pl),
                vertex: VertexState {
                    module: &quad_shader,
                    entry_point: Some("vs_quad"),
                    compilation_options: Default::default(),
                    buffers: &[],
                },
                fragment: Some(FragmentState {
                    module: &quad_shader,
                    entry_point: Some("fs_pass"),
                    compilation_options: Default::default(),
                    targets: &[Some(ColorTargetState {
                        format: target,
                        blend: if blend { Some(BlendState::ALPHA_BLENDING) } else { None },
                        write_mask: ColorWrites::ALL,
                    })],
                }),
                primitive: PrimitiveState::default(),
                depth_stencil: None,
                multisample: MultisampleState::default(),
                multiview: None,
                cache: None,
            })
        };
        let shape_pipeline = make_shape_pipeline(OFF_FORMAT, "shape_pipeline");
        let copy_pipeline = make_quad_pipeline(OFF_FORMAT, true, "copy_pipeline");
        let blit_pipeline = make_quad_pipeline(format, false, "blit_pipeline");

        let shape_globals_buf = device.create_buffer(&BufferDescriptor {
            label: Some("shape_globals"),
            size: 16,
            usage: BufferUsages::UNIFORM | BufferUsages::COPY_DST,
            mapped_at_creation: false,
        });
        let pglobals_buf = device.create_buffer(&BufferDescriptor {
            label: Some("pglobals"),
            size: 16,
            usage: BufferUsages::UNIFORM | BufferUsages::COPY_DST,
            mapped_at_creation: false,
        });
        let shape_globals_bg = device.create_bind_group(&BindGroupDescriptor {
            label: Some("shape_globals_bg"),
            layout: &shape_layout,
            entries: &[BindGroupEntry {
                binding: 0,
                resource: shape_globals_buf.as_entire_binding(),
            }],
        });

        let atlas_texture = device.create_texture(&TextureDescriptor {
            label: Some("atlas"),
            size: Extent3d {
                width: ATLAS_SIZE,
                height: ATLAS_SIZE,
                depth_or_array_layers: 1,
            },
            mip_level_count: 1,
            sample_count: 1,
            dimension: TextureDimension::D2,
            format: TextureFormat::R8Unorm,
            usage: TextureUsages::TEXTURE_BINDING | TextureUsages::COPY_DST,
            view_formats: &[],
        });
        let atlas_view = atlas_texture.create_view(&TextureViewDescriptor::default());
        let atlas_sampler = device.create_sampler(&SamplerDescriptor {
            label: Some("atlas_sampler"),
            address_mode_u: wgpu::AddressMode::ClampToEdge,
            address_mode_v: wgpu::AddressMode::ClampToEdge,
            address_mode_w: wgpu::AddressMode::ClampToEdge,
            mag_filter: wgpu::FilterMode::Linear,
            min_filter: wgpu::FilterMode::Linear,
            mipmap_filter: wgpu::FilterMode::Nearest,
            ..Default::default()
        });
        let pass_sampler = device.create_sampler(&SamplerDescriptor {
            label: Some("pass_sampler"),
            address_mode_u: wgpu::AddressMode::ClampToEdge,
            address_mode_v: wgpu::AddressMode::ClampToEdge,
            address_mode_w: wgpu::AddressMode::ClampToEdge,
            mag_filter: wgpu::FilterMode::Linear,
            min_filter: wgpu::FilterMode::Linear,
            ..Default::default()
        });
        let atlas_bg = device.create_bind_group(&BindGroupDescriptor {
            label: Some("atlas_bg"),
            layout: &tex_layout,
            entries: &[
                BindGroupEntry {
                    binding: 0,
                    resource: BindingResource::TextureView(&atlas_view),
                },
                BindGroupEntry {
                    binding: 1,
                    resource: BindingResource::Sampler(&atlas_sampler),
                },
            ],
        });
        let zeros = vec![0u8; (ATLAS_SIZE * ATLAS_SIZE) as usize];
        queue.write_texture(
            TexelCopyTextureInfo {
                texture: &atlas_texture,
                mip_level: 0,
                origin: wgpu::Origin3d::ZERO,
                aspect: TextureAspect::All,
            },
            &zeros,
            TexelCopyBufferLayout {
                offset: 0,
                bytes_per_row: Some(ATLAS_SIZE),
                rows_per_image: Some(ATLAS_SIZE),
            },
            Extent3d {
                width: ATLAS_SIZE,
                height: ATLAS_SIZE,
                depth_or_array_layers: 1,
            },
        );

        let blur_w = (target_w / 4).max(1);
        let blur_h = (target_h / 4).max(1);
        let off_usage = TextureUsages::RENDER_ATTACHMENT | TextureUsages::TEXTURE_BINDING;
        let scene = make_tex(&device, target_w, target_h, OFF_FORMAT, off_usage, "scene");
        let fg = make_tex(&device, target_w, target_h, OFF_FORMAT, off_usage, "fg");
        let blur_a = make_tex(&device, blur_w, blur_h, OFF_FORMAT, off_usage, "blur_a");
        let blur_b = make_tex(&device, blur_w, blur_h, OFF_FORMAT, off_usage, "blur_b");
        let tex_bg = |layout: &BindGroupLayout, view: &TextureView, label: &str| {
            device.create_bind_group(&BindGroupDescriptor {
                label: Some(label),
                layout,
                entries: &[
                    BindGroupEntry {
                        binding: 0,
                        resource: BindingResource::TextureView(view),
                    },
                    BindGroupEntry {
                        binding: 1,
                        resource: BindingResource::Sampler(&pass_sampler),
                    },
                ],
            })
        };
        let pass_src_bg = [
            tex_bg(&tex_layout, &scene.1, "src_scene"),
            tex_bg(&tex_layout, &fg.1, "src_fg"),
            tex_bg(&tex_layout, &blur_a.1, "src_blur_a"),
            tex_bg(&tex_layout, &blur_b.1, "src_blur_b"),
        ];

        let inst_cap = 512 * 1024u64;
        let inst_buf = device.create_buffer(&BufferDescriptor {
            label: Some("instances"),
            size: inst_cap,
            usage: BufferUsages::VERTEX | BufferUsages::COPY_DST,
            mapped_at_creation: false,
        });

        Ok(Self {
            device,
            queue,
            surface,
            config,
            surface_is_srgb,
            target_w,
            target_h,
            blur_w,
            blur_h,
            scene_view: scene.1,
            fg_view: fg.1,
            blur_a_view: blur_a.1,
            blur_b_view: blur_b.1,
            shape_pipeline,
            copy_pipeline,
            blit_pipeline,
            shape_globals_buf,
            pglobals_buf,
            shape_globals_bg,
            shape_layout,
            tex_layout,
            pass_layout,
            atlas_texture,
            atlas_view,
            atlas_sampler,
            atlas_bg,
            pass_sampler,
            pass_src_bg,
            pass_slots: Vec::new(),
            inst_buf,
            inst_cap,
            atlas: GlyphAtlas::new(ATLAS_SIZE),
            stats: RenderStats {
                frames: 0,
                instances: 0,
                glyphs: 0,
                blurs: 0,
                cpu_ms: 0.0,
            },
        })
    }

    pub fn surface_size(&self) -> (u32, u32) {
        (self.target_w, self.target_h)
    }

    pub fn resize(&mut self, width: u32, height: u32) {
        let w = width.max(1);
        let h = height.max(1);
        if w == self.target_w && h == self.target_h {
            return;
        }
        self.config.width = w;
        self.config.height = h;
        self.target_w = w;
        self.target_h = h;
        self.surface.configure(&self.device, &self.config);
        let usage = TextureUsages::RENDER_ATTACHMENT | TextureUsages::TEXTURE_BINDING;
        let scene = make_tex(&self.device, w, h, OFF_FORMAT, usage, "scene");
        let fg = make_tex(&self.device, w, h, OFF_FORMAT, usage, "fg");
        self.blur_w = (w / 4).max(1);
        self.blur_h = (h / 4).max(1);
        let blur_a = make_tex(&self.device, self.blur_w, self.blur_h, OFF_FORMAT, usage, "blur_a");
        let blur_b = make_tex(&self.device, self.blur_w, self.blur_h, OFF_FORMAT, usage, "blur_b");
        self.scene_view = scene.1;
        self.fg_view = fg.1;
        self.blur_a_view = blur_a.1;
        self.blur_b_view = blur_b.1;
        let views = [&self.scene_view, &self.fg_view, &self.blur_a_view, &self.blur_b_view];
        for (i, v) in views.iter().enumerate() {
            self.pass_src_bg[i] = self.device.create_bind_group(&BindGroupDescriptor {
                label: Some("src_bg"),
                layout: &self.tex_layout,
                entries: &[
                    BindGroupEntry {
                        binding: 0,
                        resource: BindingResource::TextureView(v),
                    },
                    BindGroupEntry {
                        binding: 1,
                        resource: BindingResource::Sampler(&self.pass_sampler),
                    },
                ],
            });
        }
        let _ = (&self.atlas_texture, &self.atlas_view, &self.atlas_sampler, &self.shape_layout);
    }

    fn ensure_inst_capacity(&mut self, needed: usize) {
        let need = (needed as u64 * INST_SIZE as u64).next_power_of_two().max(512 * 1024);
        if need > self.inst_cap {
            self.inst_cap = need;
            self.inst_buf = self.device.create_buffer(&BufferDescriptor {
                label: Some("instances"),
                size: self.inst_cap,
                usage: BufferUsages::VERTEX | BufferUsages::COPY_DST,
                mapped_at_creation: false,
            });
        }
    }

    fn ensure_slots(&mut self, n: usize) {
        while self.pass_slots.len() < n {
            let buf = self.device.create_buffer(&BufferDescriptor {
                label: Some("pass_u"),
                size: PASS_SIZE as u64,
                usage: BufferUsages::UNIFORM | BufferUsages::COPY_DST,
                mapped_at_creation: false,
            });
            let bg = self.device.create_bind_group(&BindGroupDescriptor {
                label: Some("pass_bg"),
                layout: &self.pass_layout,
                entries: &[
                    BindGroupEntry {
                        binding: 0,
                        resource: self.pglobals_buf.as_entire_binding(),
                    },
                    BindGroupEntry {
                        binding: 1,
                        resource: buf.as_entire_binding(),
                    },
                ],
            });
            self.pass_slots.push(PassSlot { buf, bg });
        }
    }

    pub fn render(&mut self, ui: &Ui, scale: f32, motion_px: f32) -> Result<(), String> {
        let t0 = Instant::now();
        let scale = if scale.is_finite() && scale > 0.01 { scale } else { 1.0 };
        let sw = self.target_w as f32 / scale;
        let sh = self.target_h as f32 / scale;
        let frame = match self.surface.get_current_texture() {
            Ok(f) => f,
            Err(SurfaceError::Lost) | Err(SurfaceError::Outdated) => {
                self.surface.configure(&self.device, &self.config);
                return Ok(());
            }
            Err(SurfaceError::Timeout) => return Ok(()),
            Err(SurfaceError::OutOfMemory) | Err(SurfaceError::Other) => {
                return Err("surface acquisition failed".to_string());
            }
        };
        let frame_view = frame.texture.create_view(&TextureViewDescriptor::default());

        self.atlas.begin_frame();
        let mut insts: Vec<Inst> = Vec::with_capacity(1024);
        let mut fg_ops: Vec<FgOp> = Vec::new();
        let mut pass_datas: Vec<PassData> = Vec::new();

        let full_clip = Rect::new(0.0, 0.0, sw, sh);
        for d in &ui.bg {
            push_draw(&mut self.atlas, d, scale, full_clip, &mut insts);
        }
        let bg_count = insts.len() as u32;
        let mut fg_start = insts.len() as u32;
        let mut seg_start = fg_start;
        for d in &ui.fg {
            if let Draw::Blur { r, radius, tint, corner, fade_bottom } = d {
                if r.w > 0.5 && r.h > 0.5 {
                    let cur = insts.len() as u32;
                    if cur > seg_start {
                        fg_ops.push(FgOp::Insts {
                            start: seg_start,
                            end: cur,
                        });
                    }
                    fg_ops.push(FgOp::Blur {
                        rect: *r,
                        radius: *radius,
                        tint: *tint,
                        corner: *corner,
                        fade_bottom: *fade_bottom,
                    });
                    seg_start = cur;
                }
            } else {
                push_draw(&mut self.atlas, d, scale, full_clip, &mut insts);
            }
        }
        let cur = insts.len() as u32;
        if cur > seg_start {
            fg_ops.push(FgOp::Insts {
                start: seg_start,
                end: cur,
            });
        }
        fg_start = fg_start.min(cur);
        let _ = fg_start;

        let copy_fg = PassData {
            dst: [0.0, 0.0, sw, sh],
            uv: [0.0, 0.0, 1.0, 1.0],
            clamp_uv: [0.0, 0.0, 1.0, 1.0],
            params: [4.0, motion_px.max(0.0), 0.0, 0.0],
            tint: [0.0; 4],
            misc: [0.0; 4],
        };
        pass_datas.push(copy_fg);
        let mut blur_count = 0u32;
        for op in &fg_ops {
            if let FgOp::Blur { rect, radius, tint, corner, fade_bottom } = op {
                blur_count += 1;
                let pad = radius * 2.2 + 2.0;
                let px0 = (rect.x - pad).max(0.0);
                let py0 = (rect.y - pad).max(0.0);
                let px1 = (rect.x + rect.w + pad).min(sw);
                let py1 = (rect.y + rect.h + pad).min(sh);
                let pw = (px1 - px0).max(1.0);
                let ph = (py1 - py0).max(1.0);
                let copy_blur = PassData {
                    dst: [0.0, 0.0, self.blur_w as f32, self.blur_h as f32],
                    uv: [px0 / sw, py0 / sh, px1 / sw, py1 / sh],
                    clamp_uv: [px0 / sw, py0 / sh, px1 / sw, py1 / sh],
                    params: [0.0, 0.0, 0.0, 0.0],
                    tint: [0.0; 4],
                    misc: [0.0; 4],
                };
                let step_x = (radius * 0.24 / pw).clamp(0.002, 0.11);
                let step_y = (radius * 0.24 / ph).clamp(0.002, 0.11);
                let blur_h = PassData {
                    dst: [0.0, 0.0, self.blur_w as f32, self.blur_h as f32],
                    uv: [0.0, 0.0, 1.0, 1.0],
                    clamp_uv: [0.0, 0.0, 1.0, 1.0],
                    params: [1.0, step_x, 0.0, 0.0],
                    tint: [0.0; 4],
                    misc: [0.0; 4],
                };
                let blur_v = PassData {
                    dst: [0.0, 0.0, self.blur_w as f32, self.blur_h as f32],
                    uv: [0.0, 0.0, 1.0, 1.0],
                    clamp_uv: [0.0, 0.0, 1.0, 1.0],
                    params: [2.0, 0.0, step_y, 0.0],
                    tint: [0.0; 4],
                    misc: [0.0; 4],
                };
                let comp = PassData {
                    dst: [rect.x, rect.y, rect.w, rect.h],
                    uv: [
                        (rect.x - px0) / pw,
                        (rect.y - py0) / ph,
                        (rect.x + rect.w - px0) / pw,
                        (rect.y + rect.h - py0) / ph,
                    ],
                    clamp_uv: [0.0, 0.0, 1.0, 1.0],
                    params: [3.0, 0.0, 0.0, *corner],
                    tint: unpack_f_lin(*tint),
                    misc: [0.0, if *fade_bottom { 1.0 } else { 0.0 }, 0.0, 0.0],
                };
                pass_datas.push(copy_blur);
                pass_datas.push(blur_h);
                pass_datas.push(blur_v);
                pass_datas.push(comp);
            }
        }
        let blit_slot = pass_datas.len();
        let blit = PassData {
            dst: [0.0, 0.0, sw, sh],
            uv: [0.0, 0.0, 1.0, 1.0],
            clamp_uv: [0.0, 0.0, 1.0, 1.0],
            params: [0.0, 0.0, 0.0, 0.0],
            tint: [0.0; 4],
            misc: [if self.surface_is_srgb { 0.0 } else { 1.0 }, 0.0, 0.0, 0.0],
        };
        pass_datas.push(blit);

        let mut g = Vec::with_capacity(16);
        g.extend_from_slice(&sw.to_ne_bytes());
        g.extend_from_slice(&sh.to_ne_bytes());
        g.extend_from_slice(&(self.target_w as f32).to_ne_bytes());
        g.extend_from_slice(&(self.target_h as f32).to_ne_bytes());
        self.queue.write_buffer(&self.shape_globals_buf, 0, &g);
        self.queue.write_buffer(&self.pglobals_buf, 0, &g);

        self.ensure_slots(pass_datas.len());
        for (i, pd) in pass_datas.iter().enumerate() {
            self.queue.write_buffer(&self.pass_slots[i].buf, 0, &pd.to_bytes());
        }

        if !insts.is_empty() {
            self.ensure_inst_capacity(insts.len());
            let bytes = unsafe {
                std::slice::from_raw_parts(insts.as_ptr() as *const u8, insts.len() * INST_SIZE)
            };
            self.queue.write_buffer(&self.inst_buf, 0, bytes);
        }

        self.flush_atlas();

        let clear_bg = wgpu::Color {
            r: srgb_to_linear(8.0 / 255.0) as f64,
            g: srgb_to_linear(9.0 / 255.0) as f64,
            b: srgb_to_linear(12.0 / 255.0) as f64,
            a: 1.0,
        };
        let mut encoder = self
            .device
            .create_command_encoder(&CommandEncoderDescriptor { label: Some("frame") });
        {
            let mut pass = encoder.begin_render_pass(&RenderPassDescriptor {
                label: Some("bg_pass"),
                color_attachments: &[Some(RenderPassColorAttachment {
                    view: &self.scene_view,
                    resolve_target: None,
                    ops: Operations {
                        load: LoadOp::Clear(clear_bg),
                        store: StoreOp::Store,
                    },
                })],
                depth_stencil_attachment: None,
                timestamp_writes: None,
                occlusion_query_set: None,
            });
            if bg_count > 0 {
                pass.set_pipeline(&self.shape_pipeline);
                pass.set_bind_group(0, &self.shape_globals_bg, &[]);
                pass.set_bind_group(1, &self.atlas_bg, &[]);
                pass.set_vertex_buffer(0, self.inst_buf.slice(0..bg_count as u64 * INST_SIZE as u64));
                pass.draw(0..6, 0..bg_count);
            }
        }

        let mut next_slot = 1usize;
        {
            let mut pass = encoder.begin_render_pass(&RenderPassDescriptor {
                label: Some("fg_pass"),
                color_attachments: &[Some(RenderPassColorAttachment {
                    view: &self.fg_view,
                    resolve_target: None,
                    ops: Operations {
                        load: LoadOp::Clear(wgpu::Color::BLACK),
                        store: StoreOp::Store,
                    },
                })],
                depth_stencil_attachment: None,
                timestamp_writes: None,
                occlusion_query_set: None,
            });
            pass.set_pipeline(&self.copy_pipeline);
            pass.set_bind_group(0, &self.pass_slots[0].bg, &[]);
            pass.set_bind_group(1, &self.pass_src_bg[SRC_SCENE], &[]);
            pass.draw(0..3, 0..1);
            for op in &fg_ops {
                match op {
                    FgOp::Insts { start, end } => {
                        let n = end - start;
                        if n == 0 {
                            continue;
                        }
                        pass.set_pipeline(&self.shape_pipeline);
                        pass.set_bind_group(0, &self.shape_globals_bg, &[]);
                        pass.set_bind_group(1, &self.atlas_bg, &[]);
                        let s = *start as u64 * INST_SIZE as u64;
                        let e = *end as u64 * INST_SIZE as u64;
                        pass.set_vertex_buffer(0, self.inst_buf.slice(s..e));
                        pass.draw(0..6, 0..n);
                    }
                    FgOp::Blur { .. } => {
                        drop(pass);
                        let s_copy = next_slot;
                        let s_h = next_slot + 1;
                        let s_v = next_slot + 2;
                        let s_comp = next_slot + 3;
                        next_slot += 4;
                        run_quad(
                            &mut encoder,
                            &self.copy_pipeline,
                            &self.blur_a_view,
                            &self.pass_slots[s_copy].bg,
                            &self.pass_src_bg[SRC_FG],
                        );
                        run_quad(
                            &mut encoder,
                            &self.copy_pipeline,
                            &self.blur_b_view,
                            &self.pass_slots[s_h].bg,
                            &self.pass_src_bg[SRC_BLUR_A],
                        );
                        run_quad(
                            &mut encoder,
                            &self.copy_pipeline,
                            &self.blur_a_view,
                            &self.pass_slots[s_v].bg,
                            &self.pass_src_bg[SRC_BLUR_B],
                        );
                        pass = encoder.begin_render_pass(&RenderPassDescriptor {
                            label: Some("fg_resume"),
                            color_attachments: &[Some(RenderPassColorAttachment {
                                view: &self.fg_view,
                                resolve_target: None,
                                ops: Operations {
                                    load: LoadOp::Load,
                                    store: StoreOp::Store,
                                },
                            })],
                            depth_stencil_attachment: None,
                            timestamp_writes: None,
                            occlusion_query_set: None,
                        });
                        pass.set_pipeline(&self.copy_pipeline);
                        pass.set_bind_group(0, &self.pass_slots[s_comp].bg, &[]);
                        pass.set_bind_group(1, &self.pass_src_bg[SRC_BLUR_A], &[]);
                        pass.draw(0..3, 0..1);
                    }
                }
            }
            drop(pass);
        }
        run_quad(
            &mut encoder,
            &self.blit_pipeline,
            &frame_view,
            &self.pass_slots[blit_slot].bg,
            &self.pass_src_bg[SRC_FG],
        );
        self.queue.submit(std::iter::once(encoder.finish()));
        frame.present();
        self.stats.frames += 1;
        self.stats.instances = insts.len() as u32;
        self.stats.blurs = blur_count;
        self.stats.cpu_ms = t0.elapsed().as_secs_f32() * 1000.0;
        Ok(())
    }

    fn flush_atlas(&mut self) {
        if self.atlas.reset {
            self.atlas.reset = false;
            let zeros = vec![0u8; (ATLAS_SIZE * ATLAS_SIZE) as usize];
            self.queue.write_texture(
                TexelCopyTextureInfo {
                    texture: &self.atlas_texture,
                    mip_level: 0,
                    origin: wgpu::Origin3d::ZERO,
                    aspect: TextureAspect::All,
                },
                &zeros,
                TexelCopyBufferLayout {
                    offset: 0,
                    bytes_per_row: Some(ATLAS_SIZE),
                    rows_per_image: Some(ATLAS_SIZE),
                },
                Extent3d {
                    width: ATLAS_SIZE,
                    height: ATLAS_SIZE,
                    depth_or_array_layers: 1,
                },
            );
        }
        let uploads = std::mem::take(&mut self.atlas.uploads);
        for u in uploads {
            self.queue.write_texture(
                TexelCopyTextureInfo {
                    texture: &self.atlas_texture,
                    mip_level: 0,
                    origin: wgpu::Origin3d {
                        x: u.x,
                        y: u.y,
                        z: 0,
                    },
                    aspect: TextureAspect::All,
                },
                &u.data,
                TexelCopyBufferLayout {
                    offset: 0,
                    bytes_per_row: Some(u.w),
                    rows_per_image: Some(u.h),
                },
                Extent3d {
                    width: u.w,
                    height: u.h,
                    depth_or_array_layers: 1,
                },
            );
        }
    }
}

fn make_tex(
    device: &Device,
    w: u32,
    h: u32,
    format: TextureFormat,
    usage: TextureUsages,
    label: &str,
) -> (Texture, TextureView) {
    let tex = device.create_texture(&TextureDescriptor {
        label: Some(label),
        size: Extent3d {
            width: w.max(1),
            height: h.max(1),
            depth_or_array_layers: 1,
        },
        mip_level_count: 1,
        sample_count: 1,
        dimension: TextureDimension::D2,
        format,
        usage,
        view_formats: &[],
    });
    let view = tex.create_view(&TextureViewDescriptor::default());
    (tex, view)
}

fn run_quad(
    encoder: &mut CommandEncoder,
    pipeline: &RenderPipeline,
    view: &TextureView,
    slot_bg: &BindGroup,
    src_bg: &BindGroup,
) {
    let mut pass = encoder.begin_render_pass(&RenderPassDescriptor {
        label: Some("quad_pass"),
        color_attachments: &[Some(RenderPassColorAttachment {
            view,
            resolve_target: None,
            ops: Operations {
                load: LoadOp::Clear(wgpu::Color::BLACK),
                store: StoreOp::Store,
            },
        })],
        depth_stencil_attachment: None,
        timestamp_writes: None,
        occlusion_query_set: None,
    });
    pass.set_pipeline(pipeline);
    pass.set_bind_group(0, slot_bg, &[]);
    pass.set_bind_group(1, src_bg, &[]);
    pass.draw(0..3, 0..1);
}

fn unpack_f_lin(c: u32) -> [f32; 4] {
    [
        srgb_to_linear(((c >> 16) & 0xFF) as f32 / 255.0),
        srgb_to_linear(((c >> 8) & 0xFF) as f32 / 255.0),
        srgb_to_linear((c & 0xFF) as f32 / 255.0),
        ((c >> 24) & 0xFF) as f32 / 255.0,
    ]
}

fn srgb_to_linear(c: f32) -> f32 {
    if c <= 0.04045 {
        c / 12.92
    } else {
        ((c + 0.055) / 1.055).powf(2.4)
    }
}

fn clip_arr(clip: Option<Rect>, full: Rect) -> [f32; 4] {
    let c = clip.unwrap_or(full);
    [c.x, c.y, c.w, c.h]
}

fn push_draw(atlas: &mut GlyphAtlas, d: &Draw, scale: f32, full: Rect, out: &mut Vec<Inst>) {
    match d {
        Draw::Rect {
            r,
            radius,
            rot,
            fill,
            fill2,
            border,
            bw,
            clip,
        } => {
            if r.w <= 0.0 || r.h <= 0.0 {
                return;
            }
            let has_border = *bw > 0.0 && ((*border >> 24) & 0xFF) > 0;
            let has_fill = ((*fill >> 24) & 0xFF) > 0 || ((*fill2 >> 24) & 0xFF) > 0;
            if !has_fill && !has_border {
                return;
            }
            out.push(Inst {
                rect: [r.x, r.y, r.w, r.h],
                params: [*radius, *rot, if has_border { *bw } else { 0.0 }, 0.0],
                colors: [*fill, *fill2, *border, 0],
                clip: clip_arr(*clip, full),
                extra: [0.0; 4],
            });
        }
        Draw::Circle { cx, cy, r, color, clip } => {
            if *r <= 0.0 || ((*color >> 24) & 0xFF) == 0 {
                return;
            }
            out.push(Inst {
                rect: [cx - r, cy - r, r * 2.0, r * 2.0],
                params: [*r, 0.0, 0.0, 1.0],
                colors: [*color, *color, 0, 0],
                clip: clip_arr(*clip, full),
                extra: [0.0; 4],
            });
        }
        Draw::Text {
            x,
            y,
            size,
            color,
            text,
            align,
            weight,
            mono,
            clip,
        } => {
            if text.is_empty() || ((*color >> 24) & 0xFF) == 0 {
                return;
            }
            emit_text(atlas, text, *x, *y, *size, *color, *align, *weight, *mono, *clip, scale, full, out);
        }
        Draw::Wheel {
            cx,
            cy,
            r,
            hue,
            sat,
            clip,
        } => {
            if *r <= 0.0 {
                return;
            }
            out.push(Inst {
                rect: [cx - r, cy - r, r * 2.0, r * 2.0],
                params: [*r, 0.0, 0.0, 2.0],
                colors: [0, 0, 0, 0],
                clip: clip_arr(*clip, full),
                extra: [*hue, *sat, 0.0, 0.0],
            });
        }
        Draw::Icon {
            r,
            icon,
            color,
            rot,
            clip,
        } => {
            if r.w <= 0.0 || r.h <= 0.0 || ((*color >> 24) & 0xFF) == 0 {
                return;
            }
            let slot = atlas.icon_slot(*icon, r.w * scale);
            if slot.w > 0.0 && slot.h > 0.0 {
                out.push(Inst {
                    rect: [r.x, r.y, r.w, r.h],
                    params: [0.0, *rot, 0.0, 3.0],
                    colors: [*color, *color, 0, 0],
                    clip: clip_arr(*clip, full),
                    extra: [slot.u0, slot.v0, slot.u1, slot.v1],
                });
            }
        }
        Draw::Image { .. } | Draw::Blur { .. } => {}
    }
}

#[allow(clippy::too_many_arguments)]
fn emit_text(
    atlas: &mut GlyphAtlas,
    text: &str,
    x: f32,
    y: f32,
    size: f32,
    color: u32,
    align: u8,
    weight: u8,
    mono: bool,
    clip: Option<Rect>,
    scale: f32,
    full: Rect,
    out: &mut Vec<Inst>,
) {
    let cl = clip.unwrap_or(full);
    let tw = crate::ui::draw::text_width_styled(text, size, mono);
    let start_x = if align == 1 {
        x - tw * 0.5
    } else if align == 2 {
        x - tw
    } else {
        x
    };
    let qphys = ((size * scale * 4.0).round().max(4.0)) / 4.0;
    let font = crate::ui::draw::font();
    let sf = font.as_scaled(PxScale::from(qphys));
    let ascent = sf.ascent();
    let mono_adv = qphys * 0.58;
    let mut pen_x = start_x * scale;
    let start_px = pen_x;
    let mut baseline = y * scale + ascent;
    let mut emitted = 0usize;
    for ch in text.chars() {
        if ch == '\n' {
            pen_x = start_px;
            baseline += qphys * 1.3;
            continue;
        }
        if ch == '\r' {
            continue;
        }
        let slot = atlas.slot(ch, qphys, weight);
        let cell_adv = if mono { mono_adv } else { slot.advance };
        let cell_off = if mono { (mono_adv - slot.advance) * 0.5 } else { 0.0 };
        if slot.w > 0.0 && slot.h > 0.0 {
            let gx = (pen_x + cell_off + slot.off_x) / scale;
            let gy = (baseline + slot.off_y) / scale;
            let gw = slot.w / scale;
            let gh = slot.h / scale;
            if gx + gw > cl.x && gx < cl.x + cl.w && gy + gh > cl.y && gy < cl.y + cl.h {
                out.push(Inst {
                    rect: [gx, gy, gw, gh],
                    params: [0.0, 0.0, 0.0, 3.0],
                    colors: [color, color, 0, 0],
                    clip: [cl.x, cl.y, cl.w, cl.h],
                    extra: [slot.u0, slot.v0, slot.u1, slot.v1],
                });
                emitted += 1;
                if emitted >= 8000 {
                    break;
                }
            }
        }
        pen_x += cell_adv;
    }
}

pub fn rss_kb() -> u64 {
    let Ok(s) = std::fs::read_to_string("/proc/self/statm") else {
        return 0;
    };
    let mut it = s.split_whitespace();
    let _ = it.next();
    let rss: u64 = it.next().and_then(|v| v.parse().ok()).unwrap_or(0);
    rss * 4
}

const INST_WGSL: &str = r#"
struct Globals {
    screen: vec2<f32>,
    pixel: vec2<f32>,
}

@group(0) @binding(0) var<uniform> g: Globals;
@group(1) @binding(0) var atlas_tex: texture_2d<f32>;
@group(1) @binding(1) var atlas_samp: sampler;

struct Inst {
    @location(0) rect: vec4<f32>,
    @location(1) params: vec4<f32>,
    @location(2) colors: vec4<u32>,
    @location(3) clip: vec4<f32>,
    @location(4) extra: vec4<f32>,
}

struct VOut {
    @builtin(position) pos: vec4<f32>,
    @location(0) world: vec2<f32>,
    @location(1) @interpolate(flat) rect: vec4<f32>,
    @location(2) @interpolate(flat) params: vec4<f32>,
    @location(3) @interpolate(flat) colors: vec4<u32>,
    @location(4) @interpolate(flat) clip: vec4<f32>,
    @location(5) @interpolate(flat) extra: vec4<f32>,
}

@vertex
fn vs_main(@builtin(vertex_index) vi: u32, inst: Inst) -> VOut {
    var corners = array<vec2<f32>, 6>(
        vec2<f32>(0.0, 0.0),
        vec2<f32>(1.0, 0.0),
        vec2<f32>(0.0, 1.0),
        vec2<f32>(0.0, 1.0),
        vec2<f32>(1.0, 0.0),
        vec2<f32>(1.0, 1.0),
    );
    let corner = corners[vi];
    let local = (corner - vec2<f32>(0.5, 0.5)) * inst.rect.zw;
    let cc = cos(inst.params.y);
    let ss = sin(inst.params.y);
    let rp = vec2<f32>(local.x * cc - local.y * ss, local.x * ss + local.y * cc);
    let world = inst.rect.xy + inst.rect.zw * 0.5 + rp;
    let ndc = vec2<f32>(world.x / g.screen.x * 2.0 - 1.0, 1.0 - world.y / g.screen.y * 2.0);
    var o: VOut;
    o.pos = vec4<f32>(ndc, 0.0, 1.0);
    o.world = world;
    o.rect = inst.rect;
    o.params = inst.params;
    o.colors = inst.colors;
    o.clip = inst.clip;
    o.extra = inst.extra;
    return o;
}

fn to_lin(rgb: vec3<f32>) -> vec3<f32> {
    let lo = rgb / 12.92;
    let hi = pow((rgb + vec3<f32>(0.055)) / 1.055, vec3<f32>(2.4));
    return select(hi, lo, rgb <= vec3<f32>(0.04045));
}

fn col(c: u32) -> vec4<f32> {
    let a = f32((c >> 24u) & 255u) / 255.0;
    let r = f32((c >> 16u) & 255u) / 255.0;
    let gg = f32((c >> 8u) & 255u) / 255.0;
    let b = f32(c & 255u) / 255.0;
    return vec4<f32>(to_lin(vec3<f32>(r, gg, b)), a);
}

fn sd_rbox(p: vec2<f32>, hs: vec2<f32>, rad: f32) -> f32 {
    let q = abs(p) - hs + vec2<f32>(rad);
    return min(max(q.x, q.y), 0.0) + length(max(q, vec2<f32>(0.0))) - rad;
}

fn hsv2rgb(h: f32, s: f32, val: f32) -> vec3<f32> {
    let hh = ((h % 360.0) + 360.0) % 360.0;
    let cc = val * s;
    let hp = hh / 60.0;
    let xx = cc * (1.0 - abs((hp % 2.0) - 1.0));
    var rgb = vec3<f32>(0.0);
    if (hp < 1.0) {
        rgb = vec3<f32>(cc, xx, 0.0);
    } else if (hp < 2.0) {
        rgb = vec3<f32>(xx, cc, 0.0);
    } else if (hp < 3.0) {
        rgb = vec3<f32>(0.0, cc, xx);
    } else if (hp < 4.0) {
        rgb = vec3<f32>(0.0, xx, cc);
    } else if (hp < 5.0) {
        rgb = vec3<f32>(xx, 0.0, cc);
    } else {
        rgb = vec3<f32>(cc, 0.0, xx);
    }
    return rgb + vec3<f32>(val - cc);
}

@fragment
fn fs_main(v: VOut) -> @location(0) vec4<f32> {
    let ppu = g.pixel.x / g.screen.x;
    let w = v.pos.xy * g.screen / g.pixel;
    if (w.x < v.clip.x || w.y < v.clip.y || w.x > v.clip.x + v.clip.z || w.y > v.clip.y + v.clip.w) {
        discard;
    }
    let kind = i32(v.params.w + 0.5);
    let center = v.rect.xy + v.rect.zw * 0.5;
    if (kind == 3) {
        let cc = cos(v.params.y);
        let ss = sin(v.params.y);
        let q = w - center;
        let p = vec2<f32>(q.x * cc + q.y * ss, -q.x * ss + q.y * cc);
        let f = (p + v.rect.zw * 0.5) / v.rect.zw;
        if (f.x < 0.0 || f.y < 0.0 || f.x > 1.0 || f.y > 1.0) {
            discard;
        }
        let uv = mix(v.extra.xy, v.extra.zw, clamp(f, vec2<f32>(0.0), vec2<f32>(1.0)));
        let cov = textureSample(atlas_tex, atlas_samp, uv).r;
        let c = col(v.colors.x);
        return vec4<f32>(c.rgb, c.a * cov);
    }
    if (kind == 2) {
        let rad = v.rect.z * 0.5;
        let rel = w - center;
        let d = length(rel) - rad;
        let cov = clamp(0.5 - d * ppu, 0.0, 1.0);
        if (cov <= 0.0) {
            discard;
        }
        let hue = degrees(atan2(rel.y, rel.x));
        let sat = clamp(length(rel) / max(rad - 1.0, 1.0), 0.0, 1.0);
        return vec4<f32>(to_lin(hsv2rgb(hue, sat, 1.0)), cov);
    }
    let cc = cos(v.params.y);
    let ss = sin(v.params.y);
    let q = w - center;
    let p = vec2<f32>(q.x * cc + q.y * ss, -q.x * ss + q.y * cc);
    let hs = v.rect.zw * 0.5;
    let rad = clamp(v.params.x, 0.0, min(hs.x, hs.y));
    let d = sd_rbox(p, hs, rad);
    let outer = clamp(0.5 - d * ppu, 0.0, 1.0);
    if (outer <= 0.0) {
        discard;
    }
    let gt = clamp((w.y - v.rect.y) / max(v.rect.w, 0.001), 0.0, 1.0);
    let fill = mix(col(v.colors.x), col(v.colors.y), gt);
    let bw = v.params.z;
    if (bw > 0.0) {
        let r2 = max(rad - bw, 0.0);
        let hs2 = max(hs - vec2<f32>(bw), vec2<f32>(0.0));
        let d2 = sd_rbox(p, hs2, r2);
        let inner = clamp(0.5 - d2 * ppu, 0.0, 1.0);
        let sc = col(v.colors.z);
        let wf = fill.a * inner;
        let ws = sc.a * max(outer - inner, 0.0);
        let tot = wf + ws;
        if (tot <= 0.0001) {
            discard;
        }
        return vec4<f32>((fill.rgb * wf + sc.rgb * ws) / tot, tot);
    }
    return vec4<f32>(fill.rgb, fill.a * outer);
}
"#;

const QUAD_WGSL: &str = r#"
struct PGlobals {
    screen: vec2<f32>,
    pixel: vec2<f32>,
}

@group(0) @binding(0) var<uniform> pg: PGlobals;

struct PassU {
    dst: vec4<f32>,
    uv: vec4<f32>,
    clamp_uv: vec4<f32>,
    params: vec4<f32>,
    tint: vec4<f32>,
    misc: vec4<f32>,
}

@group(0) @binding(1) var<uniform> pu: PassU;
@group(1) @binding(0) var src_tex: texture_2d<f32>;
@group(1) @binding(1) var src_samp: sampler;

struct POut {
    @builtin(position) pos: vec4<f32>,
    @location(0) uvout: vec2<f32>,
}

@vertex
fn vs_quad(@builtin(vertex_index) vi: u32) -> POut {
    var pts = array<vec2<f32>, 3>(
        vec2<f32>(-1.0, -1.0),
        vec2<f32>(3.0, -1.0),
        vec2<f32>(-1.0, 3.0),
    );
    let ndc = pts[vi];
    var o: POut;
    o.pos = vec4<f32>(ndc, 0.0, 1.0);
    o.uvout = vec2<f32>(ndc.x * 0.5 + 0.5, 0.5 - ndc.y * 0.5);
    return o;
}

fn srgb_out(c: vec3<f32>) -> vec3<f32> {
    if (pu.misc.x < 0.5) {
        return c;
    }
    let lo = c * 12.92;
    let hi = 1.055 * pow(max(c, vec3<f32>(0.0)), vec3<f32>(1.0 / 2.4)) - 0.055;
    return select(hi, lo, c <= vec3<f32>(0.0031308));
}

@fragment
fn fs_pass(v: POut) -> @location(0) vec4<f32> {
    let mode = i32(pu.params.x + 0.5);
    if (mode == 4) {
        let motion = pu.params.y;
        if (motion < 0.8) {
            return vec4<f32>(textureSample(src_tex, src_samp, v.uvout).rgb, 1.0);
        }
        let stp = motion / pg.screen.x / 6.0;
        var acc = vec3<f32>(0.0);
        var wsum = 0.0;
        for (var i = -6; i <= 6; i = i + 1) {
            let fi = f32(i);
            let wt = exp(-0.5 * (fi / 2.8) * (fi / 2.8));
            let ux = clamp(v.uvout.x + fi * stp, 0.0, 1.0);
            acc = acc + textureSample(src_tex, src_samp, vec2<f32>(ux, v.uvout.y)).rgb * wt;
            wsum = wsum + wt;
        }
        return vec4<f32>(acc / wsum, 1.0);
    }
    let w = v.pos.xy * pg.screen / pg.pixel;
    if (mode == 3) {
        if (w.x < pu.dst.x || w.y < pu.dst.y || w.x > pu.dst.x + pu.dst.z || w.y > pu.dst.y + pu.dst.w) {
            discard;
        }
        let ppu = pg.pixel.x / pg.screen.x;
        let hsz = pu.dst.zw * 0.5;
        let q = w - (pu.dst.xy + hsz);
        let rad = clamp(pu.params.w, 0.0, min(hsz.x, hsz.y));
        let qq = abs(q) - hsz + vec2<f32>(rad);
        let d = min(max(qq.x, qq.y), 0.0) + length(max(qq, vec2<f32>(0.0))) - rad;
        let cov = clamp(0.5 - d * ppu, 0.0, 1.0);
        if (cov <= 0.0) {
            discard;
        }
        let f = (w - pu.dst.xy) / pu.dst.zw;
        let uv = mix(pu.uv.xy, pu.uv.zw, clamp(f, vec2<f32>(0.0), vec2<f32>(1.0)));
        let c = textureSample(src_tex, src_samp, uv);
        let rgb = mix(c.rgb, pu.tint.rgb, pu.tint.a);
        let fade = select(1.0, 1.0 - smoothstep(0.08, 1.0, clamp(f.y, 0.0, 1.0)), pu.misc.y > 0.5);
        return vec4<f32>(rgb, cov * fade);
    }
    if (mode == 1 || mode == 2) {
        let stp = pu.params.yz;
        var acc = vec3<f32>(0.0);
        var wsum = 0.0;
        for (var i = -5; i <= 5; i = i + 1) {
            let fi = f32(i);
            let wt = exp(-0.5 * (fi / 2.5) * (fi / 2.5));
            let u = clamp(v.uvout + stp * fi, pu.uv.xy, pu.uv.zw);
            acc = acc + textureSample(src_tex, src_samp, u).rgb * wt;
            wsum = wsum + wt;
        }
        return vec4<f32>(acc / wsum, 1.0);
    }
    let u = mix(pu.uv.xy, pu.uv.zw, v.uvout);
    let c = textureSample(src_tex, src_samp, u);
    return vec4<f32>(srgb_out(c.rgb), 1.0);
}
"#;
