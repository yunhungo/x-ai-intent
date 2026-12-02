// @created 2026-12-01
// @description 将前端设置请求转交给 Android，图片始终留在原生层。
// @author yunhungo
use serde_json::{json, Value};
use tauri::{
    plugin::{Builder, PluginHandle, TauriPlugin},
    Manager, State, Wry,
};

pub fn plugin() -> TauriPlugin<Wry> {
    Builder::new("intent-android")
        .setup(|app, api| {
            app.manage(api.register_android_plugin("com.yunhung.xaiintent", "IntentBridge")?);
            Ok(())
        })
        .build()
}

async fn call(
    bridge: State<'_, PluginHandle<Wry>>,
    command: &str,
    args: Value,
) -> Result<Value, String> {
    bridge
        .run_mobile_plugin_async(command, args)
        .await
        .map_err(|error| error.to_string())
}

#[tauri::command]
pub async fn android_state(bridge: State<'_, PluginHandle<Wry>>) -> Result<Value, String> {
    call(bridge, "state", json!({})).await
}

#[tauri::command]
pub async fn set_notification(
    bridge: State<'_, PluginHandle<Wry>>,
    enabled: bool,
) -> Result<Value, String> {
    call(bridge, "setNotification", json!({ "enabled": enabled })).await
}

#[tauri::command]
pub async fn set_shortcut(
    bridge: State<'_, PluginHandle<Wry>>,
    id: String,
    enabled: bool,
) -> Result<Value, String> {
    call(
        bridge,
        "setShortcut",
        json!({ "id": id, "enabled": enabled }),
    )
    .await
}

#[tauri::command]
pub async fn open_target(
    bridge: State<'_, PluginHandle<Wry>>,
    id: String,
) -> Result<Value, String> {
    call(bridge, "openTarget", json!({ "id": id })).await
}

#[tauri::command]
pub async fn open_notification_settings(
    bridge: State<'_, PluginHandle<Wry>>,
) -> Result<Value, String> {
    call(bridge, "openNotificationSettings", json!({})).await
}

#[tauri::command]
pub async fn open_accessibility_settings(
    bridge: State<'_, PluginHandle<Wry>>,
) -> Result<Value, String> {
    call(bridge, "openAccessibilitySettings", json!({})).await
}

#[tauri::command]
pub async fn set_system_bars(
    bridge: State<'_, PluginHandle<Wry>>,
    dark: bool,
) -> Result<Value, String> {
    call(bridge, "setSystemBars", json!({ "dark": dark })).await
}
