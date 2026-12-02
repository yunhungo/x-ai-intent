// @created 2026-12-01
// @description 展示常驻通知状态与可配置的聊天应用列表。
// @author yunhungo
import { ArrowUpRight, Bell, Check } from 'lucide-react';
import { TargetBadge } from '@/components/TargetBadge/TargetBadge';
import { Toggle } from '@/components/Toggle/Toggle';
import { androidAvailable, previewTargets } from '@/features/android/android';
import type { AndroidState, ShareMode } from '@/features/android/android';
import styles from './Dashboard.module.scss';

interface Props {
  state: AndroidState | null;
  busy: boolean;
  onEnable: () => void;
  onShortcut: (id: string, enabled: boolean) => void;
  onOpen: (id: string) => void;
}

const modeLabel: Record<Exclude<ShareMode, 'direct'>, string> = {
  manual: '需手动添加截图',
  missing: '未安装',
};

export function Dashboard({ state, busy, onEnable, onShortcut, onOpen }: Props) {
  const targets = state?.targets ?? previewTargets;
  const hasShortcuts = targets.some(target => target.enabled);
  const active = state?.posted === true;
  const needsShortcut = state !== null && !hasShortcuts;
  const action = state?.allowed === false ? '授予权限' : state?.enabled ? '恢复通知' : '开启通知';

  return (
    <main id='main' className='screen'>
      <section className={`${styles.row} ${styles.notification}`} aria-labelledby='notification-title'>
        <span className={styles.notificationIcon}><Bell size={21} aria-hidden='true' /></span>
        <div className={styles.rowText}>
          <h2 className={styles.notificationName} id='notification-title'>常驻通知</h2>
          {needsShortcut ? <p className={styles.detail} role='status'>先选择至少一个应用</p> : null}
          {!androidAvailable ? <p className={styles.detail}>仅 Android 可用</p> : null}
        </div>
        {active ? (
          <span className={styles.active} role='status'><Check size={16} aria-hidden='true' />已开启</span>
        ) : (
          <button className={styles.cta} type='button' disabled={busy || !state || !hasShortcuts} onClick={onEnable}>
            {action}
          </button>
        )}
      </section>

      <section aria-labelledby='target-title'>
        <h2 id='target-title' className='section-title'>通知栏应用</h2>
        <ul className={styles.targetList}>
          {targets.map(target => (
            <li className={`${styles.row} ${styles.targetRow}`} key={target.id}>
              <TargetBadge target={target} />
              <div className={styles.rowText}>
                <p className={styles.targetName}>{target.name}</p>
                {state && target.mode !== 'direct' ? <p className={styles.detail}>{modeLabel[target.mode]}</p> : null}
              </div>
              {target.mode !== 'missing' ? (
                <button className={styles.open} type='button' aria-label={`打开 ${target.name}`}
                  onClick={() => onOpen(target.id)} disabled={busy}>
                  <ArrowUpRight size={18} aria-hidden='true' />
                </button>
              ) : null}
              <Toggle checked={target.enabled} label={`在通知栏显示 ${target.name}`}
                disabled={busy || !state} onChange={enabled => onShortcut(target.id, enabled)} />
            </li>
          ))}
        </ul>
      </section>
    </main>
  );
}
