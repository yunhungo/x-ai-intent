// @created 2026-12-01
// @description 组装首页、设置路由与 Android 状态刷新。
// @author yunhungo
import { useEffect, useRef, useState } from 'react';
import { ArrowLeft, Settings as SettingsIcon, X } from 'lucide-react';
import { AppMark } from '@/components/AppMark/AppMark';
import { androidAvailable, loadState, openAccessibilitySettings, openSystemSettings, openTarget, saveNotification, saveShortcut, setSystemBars } from '@/features/android/android';
import type { AndroidState } from '@/features/android/android';
import { Dashboard } from '@/features/dashboard/Dashboard/Dashboard';
import { Settings } from '@/features/settings/Settings/Settings';
import { applyTheme, readTheme } from '@/features/settings/theme';
import styles from './App.module.scss';

function isSettings() {
  return location.hash === '#settings';
}

function openSettings() {
  location.hash = 'settings';
  history.replaceState({ fromDashboard: true }, '');
}

function returnToDashboard() {
  if (history.state?.fromDashboard === true) history.back();
  else location.replace(location.pathname + location.search);
}

export function App() {
  const [settings, setSettings] = useState(isSettings);
  const [state, setState] = useState<AndroidState | null>(null);
  const [theme, setTheme] = useState(readTheme);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const operation = useRef(false);
  const revision = useRef(0);

  useEffect(() => {
    const navigate = () => {
      setSettings(isSettings());
      window.scrollTo(0, 0);
    };
    window.addEventListener('hashchange', navigate);
    return () => window.removeEventListener('hashchange', navigate);
  }, []);

  useEffect(() => {
    applyTheme(theme);
    if (!androidAvailable) return;
    const system = window.matchMedia('(prefers-color-scheme: dark)');
    const updateBars = () => {
      const dark = theme === 'dark' || (theme === 'system' && system.matches);
      void setSystemBars(dark).catch(() => {});
    };
    updateBars();
    system.addEventListener('change', updateBars);
    return () => system.removeEventListener('change', updateBars);
  }, [theme]);

  useEffect(() => {
    if (!androidAvailable) return;
    async function refresh() {
      if (document.hidden || operation.current) return;
      const request = ++revision.current;
      try {
        const next = await loadState();
        if (request === revision.current) setState(next);
      } catch {
        if (request === revision.current) setError('无法读取 Android 设置，返回此页面可重试。');
      }
    }
    void refresh();
    window.addEventListener('focus', refresh);
    document.addEventListener('visibilitychange', refresh);
    return () => {
      revision.current += 1;
      window.removeEventListener('focus', refresh);
      document.removeEventListener('visibilitychange', refresh);
    };
  }, []);

  useEffect(() => {
    if (!error) return;
    const timeout = window.setTimeout(() => setError(''), 4500);
    return () => window.clearTimeout(timeout);
  }, [error]);

  async function run(action: () => Promise<AndroidState | void>) {
    if (operation.current) return;
    ++revision.current;
    operation.current = true;
    setBusy(true);
    setError('');
    try {
      const next = await action();
      if (next) setState(next);
    } catch (failure: unknown) {
      setError(typeof failure === 'string' ? failure : '操作失败，请重试。');
    } finally {
      operation.current = false;
      setBusy(false);
    }
  }

  return (
    <div className={styles.shell}>
      <header className={styles.header}>
        {settings ? (
          <button type='button' className={styles.headerButton} aria-label='返回首页' onClick={returnToDashboard}>
            <ArrowLeft size={22} aria-hidden='true' />
          </button>
        ) : <AppMark />}
        <h1 className={styles.brand}>{settings ? '设置' : '传书'}</h1>
        {!settings && (
          <button type='button' className={styles.headerButton} aria-label='打开设置' onClick={openSettings}>
            <SettingsIcon size={20} aria-hidden='true' />
          </button>
        )}
      </header>
      {settings ? (
        <Settings state={state} busy={busy} theme={theme} setTheme={setTheme}
          setNotification={enabled => void run(() => saveNotification(enabled))}
          onSystemSettings={() => void run(openSystemSettings)}
          onAccessibilitySettings={() => void run(openAccessibilitySettings)} />
      ) : (
        <Dashboard state={state} busy={busy}
          onEnable={() => void run(() => saveNotification(true))}
          onShortcut={(id, enabled) => void run(() => saveShortcut(id, enabled))}
          onOpen={id => void run(() => openTarget(id))} />
      )}
      {error && (
        <div className={styles.toast}>
          <span role='alert'>{error}</span>
          <button type='button' aria-label='关闭提示' onClick={() => setError('')}><X size={18} aria-hidden='true' /></button>
        </div>
      )}
    </div>
  );
}
