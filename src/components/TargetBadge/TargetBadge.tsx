// @created 2026-12-01
// @description 显示已安装应用的原生图标或未安装应用的字标。
// @author yunhungo
import type { Target } from '@/features/android/android';
import styles from './TargetBadge.module.scss';

interface Props {
  target: Pick<Target, 'mark' | 'iconPng'>;
}

export function TargetBadge({ target }: Props) {
  return target.iconPng ? (
    <img className={styles.icon} src={`data:image/png;base64,${target.iconPng}`} alt='' draggable={false} />
  ) : (
    <span className={styles.fallback} aria-hidden='true'>{target.mark}</span>
  );
}
