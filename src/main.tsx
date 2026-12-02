// @created 2026-12-01
// @description 挂载应用并加载全局主题样式。
// @author yunhungo
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from '@/App/App';
import '@/styles/tailwind.css';
import '@/styles/global.scss';

const root = document.getElementById('root');
if (root) createRoot(root).render(<StrictMode><App /></StrictMode>);
