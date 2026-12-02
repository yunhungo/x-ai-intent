// @created 2026-12-01
// @description 配置 React 编译、Tailwind 及 Tauri 本地开发端口。
// @author yunhungo
import tailwindcss from '@tailwindcss/vite';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [tailwindcss()],
  resolve: { tsconfigPaths: true },
  oxc: { jsx: { runtime: 'automatic' } },
  server: { port: 1420, strictPort: true, watch: { ignored: ['**/src-tauri/**'] } },
  build: { target: 'chrome111' },
});
