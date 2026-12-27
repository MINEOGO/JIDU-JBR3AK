use jidurs::{APP_LABEL, APP_VERSION, PACKAGE_ID};

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    if args.iter().any(|a| a == "--version" || a == "-V") {
        println!("{APP_LABEL} {APP_VERSION} ({PACKAGE_ID})");
        return;
    }
    if args.iter().any(|a| a == "--selftest") {
        let ok = jidurs::models::Screen::from_index(0).title() == "Overview";
        println!("selftest: {}", if ok { "ok" } else { "failed" });
        std::process::exit(if ok { 0 } else { 1 });
    }
    #[cfg(feature = "android-app")]
    {
        if cfg!(target_os = "android") {
            println!("{APP_LABEL} {APP_VERSION} ({PACKAGE_ID}) — Android entry point is android_main in libjidurs.so");
            return;
        }
    }
    println!("{APP_LABEL} {APP_VERSION} ({PACKAGE_ID})");
    println!("usage: jidu-rs --version | --selftest");
}
