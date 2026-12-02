// @created 2026-12-01
// @description 验证原生设置桥接数据并定义前端使用的状态。
// @author yunhungo
import { invoke, isTauri } from '@tauri-apps/api/core';

export type ShareMode = 'direct' | 'manual' | 'missing';
export interface Target {
  id: string;
  name: string;
  mark: string;
  iconPng?: string;
  enabled: boolean;
  mode: ShareMode;
}
export interface AndroidState {
  enabled: boolean;
  allowed: boolean;
  posted: boolean;
  accessibilityCapture: 'unsupported' | 'off' | 'on';
  targets: Target[];
}

export const androidAvailable = isTauri() && /Android/i.test(navigator.userAgent);
export const previewTargets: Target[] = [
  { id: 'deepseek', name: 'DeepSeek', mark: 'D', enabled: true, mode: 'missing' },
  { id: 'chatgpt', name: 'ChatGPT', mark: 'C', enabled: true, mode: 'missing' },
  { id: 'gemini', name: 'Gemini', mark: 'G', enabled: true, mode: 'missing' },
  { id: 'doubao', name: '豆包', mark: '豆', enabled: true, mode: 'missing' },
  { id: 'qianwen', name: '千问', mark: '千', enabled: false, mode: 'missing' },
  { id: 'kimi', name: 'Kimi', mark: 'K', enabled: false, mode: 'missing' },
  { id: 'qingyan', name: '智谱清言', mark: '智', enabled: false, mode: 'missing' },
  { id: 'yuanbao', name: '腾讯元宝', mark: '元', enabled: false, mode: 'missing' },
  { id: 'wenxin', name: '文心', mark: '文', enabled: false, mode: 'missing' },
  { id: 'claude', name: 'Claude', mark: 'C', enabled: false, mode: 'missing' },
  { id: 'grok', name: 'Grok', mark: 'X', enabled: false, mode: 'missing' },
  { id: 'perplexity', name: 'Perplexity', mark: 'P', enabled: false, mode: 'missing' },
];
const targetId = /^[a-z][a-z0-9-]{0,39}$/;
const pngBase64 = /^iVBORw0KGgo[A-Za-z0-9+/]+={0,2}$/;

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function isTarget(value: unknown): value is Target {
  return isRecord(value) && typeof value.id === 'string' && targetId.test(value.id)
    && typeof value.name === 'string' && value.name.length <= 60
    && typeof value.mark === 'string' && value.mark.length <= 4
    && (value.iconPng === undefined || (typeof value.iconPng === 'string'
      && value.iconPng.length <= 24_000 && pngBase64.test(value.iconPng)))
    && typeof value.enabled === 'boolean'
    && (value.mode === 'direct' || value.mode === 'manual' || value.mode === 'missing');
}

function parseState(value: unknown): AndroidState {
  if (!isRecord(value) || typeof value.enabled !== 'boolean' || typeof value.allowed !== 'boolean'
    || typeof value.posted !== 'boolean' || !Array.isArray(value.targets) || !value.targets.every(isTarget)
    || (value.accessibilityCapture !== 'unsupported' && value.accessibilityCapture !== 'off' && value.accessibilityCapture !== 'on')) {
    throw new Error('无法读取 Android 设置。');
  }
  return {
    enabled: value.enabled,
    allowed: value.allowed,
    posted: value.posted,
    accessibilityCapture: value.accessibilityCapture,
    targets: value.targets,
  };
}

export async function loadState(): Promise<AndroidState> {
  return parseState(await invoke<unknown>('android_state'));
}

export async function saveNotification(enabled: boolean): Promise<AndroidState> {
  return parseState(await invoke<unknown>('set_notification', { enabled }));
}

export async function saveShortcut(id: string, enabled: boolean): Promise<AndroidState> {
  return parseState(await invoke<unknown>('set_shortcut', { id, enabled }));
}

export async function openTarget(id: string): Promise<void> {
  await invoke<unknown>('open_target', { id });
}

export async function openSystemSettings(): Promise<void> {
  await invoke<unknown>('open_notification_settings');
}

export async function openAccessibilitySettings(): Promise<void> {
  await invoke<unknown>('open_accessibility_settings');
}

export async function setSystemBars(dark: boolean): Promise<void> {
  await invoke<unknown>('set_system_bars', { dark });
}
