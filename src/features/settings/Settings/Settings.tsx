// @created 2026-12-01
// @description 管理通知权限、无障碍截图、显示主题与截图隐私说明。
// @author yunhungo
import { ChevronRight } from 'lucide-react';
import { Toggle } from '@/components/Toggle/Toggle';
import type { AndroidState } from '@/features/android/android';
import type { Theme } from '../theme';
import styles from './Settings.module.scss';

interface Props {
  state: AndroidState | null;
  theme: Theme;
  busy: boolean;
  setTheme: (theme: Theme) => void;
  setNotification: (enabled: boolean) => void;
  onSystemSettings: () => void;
  onAccessibilitySettings: () => void;
}

const themes = [
  { id: 'system', label: '跟随系统' },
  { id: 'light', label: '浅色' },
  { id: 'dark', label: '深色' },
] as const;

export function Settings({ state, theme, busy, setTheme, setNotification, onSystemSettings, onAccessibilitySettings }: Props) {
  const noShortcuts = state?.targets.every(target => !target.enabled) === true;

  return (
    <main id='main' className='screen'>
      <section aria-labelledby='setting-notifications'>
        <h2 className='section-title' id='setting-notifications'>通知</h2>
        <div className={styles.group}>
          <div className={styles.row}>
            <div className={styles.rowText}>
              <p className={styles.label}>常驻通知</p>
              {noShortcuts ? <p className={styles.detail}>先在首页选择应用</p> : null}
            </div>
            <Toggle checked={state?.enabled ?? false} label='常驻通知'
              disabled={busy || !state || (noShortcuts && !state.enabled)} onChange={setNotification} />
          </div>
          <button className={`${styles.row} ${styles.settingsLink}`} type='button' onClick={onSystemSettings} disabled={busy || !state}>
            <span className={styles.rowText}>
              <span className={styles.label}>系统通知设置</span>
              {state?.allowed === false ? <span className={styles.detail}>未授权</span> : null}
            </span>
            <span className={styles.trailing}><ChevronRight size={18} aria-hidden='true' /></span>
          </button>
        </div>
      </section>
      {state && state.accessibilityCapture !== 'unsupported' && (
        <section aria-labelledby='setting-capture'>
          <h2 className='section-title' id='setting-capture'>截图</h2>
          <div className={styles.group}>
            <button className={`${styles.row} ${styles.settingsLink}`} type='button'
              onClick={onAccessibilitySettings} disabled={busy}>
              <span className={styles.rowText}>
                <span className={styles.label}>无障碍截图</span>
                <span className={styles.detail}>{state.accessibilityCapture === 'on' ? '已开启' : '未开启'}</span>
              </span>
              <span className={styles.trailing}><ChevronRight size={18} aria-hidden='true' /></span>
            </button>
          </div>
        </section>
      )}
      <fieldset className={styles.fieldset}>
        <legend className='section-title'>外观</legend>
        <div className={styles.group}>
          {themes.map(({ id, label }) => (
            <label className={`${styles.row} ${styles.theme}`} key={id}>
              <span>{label}</span>
              <input type='radio' name='appearance' value={id} checked={theme === id} onChange={() => setTheme(id)} />
            </label>
          ))}
        </div>
      </fieldset>
      <section aria-labelledby='setting-privacy'>
        <h2 className='section-title' id='setting-privacy'>隐私</h2>
        <p className={styles.privacy}>临时截图自动清理。手动保存后可在相册查看。</p>
      </section>
    </main>
  );
}
