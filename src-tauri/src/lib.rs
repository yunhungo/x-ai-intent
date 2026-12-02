// @created 2026-12-01
// @description 注册固定的 Android 桥接命令并启动 Tauri。
// @author yunhungo
#[cfg(target_os = "android")]
mod android;

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    let builder = tauri::Builder::default();
    #[cfg(target_os = "android")]
    let builder = builder
        .plugin(android::plugin())
        .invoke_handler(tauri::generate_handler![
            android::android_state,
            android::set_notification,
            android::set_shortcut,
            android::open_target,
            android::set_system_bars,
            android::open_notification_settings,
            android::open_accessibility_settings
        ]);

    builder
        .run(tauri::generate_context!())
        .expect("Tauri app failed");
}
