// @created 2026-12-01
// @description 为桌面开发提供 Tauri 启动入口。
// @author yunhungo
#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

fn main() {
    x_ai_intent_lib::run()
}
