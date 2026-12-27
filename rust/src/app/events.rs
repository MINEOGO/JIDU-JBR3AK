use crate::app::state::AppState;
use crate::platform::Platform;

pub type AppEffect = Box<dyn FnOnce(&mut AppState, &dyn Platform) + Send>;

pub enum AppEvent {
    Apply(AppEffect),
}
