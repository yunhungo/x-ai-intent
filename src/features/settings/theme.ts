// @created 2026-12-01
// @description 读取和保存本地外观偏好。
// @author yunhungo
export type Theme = 'system' | 'light' | 'dark';
const key = 'appearance';

export function readTheme(): Theme {
  const saved = localStorage.getItem(key);
  return saved === 'light' || saved === 'dark' ? saved : 'system';
}

export function applyTheme(theme: Theme) {
  document.documentElement.dataset.theme = theme;
  localStorage.setItem(key, theme);
}
