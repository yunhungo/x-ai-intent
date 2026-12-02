// @created 2026-12-01
// @description 显示传书的飞鸽标记。
// @author yunhungo
import pigeon from '@/assets/pigeon.svg';
import styles from './AppMark.module.scss';

export function AppMark() {
  return <img className={styles.mark} src={pigeon} alt='' />;
}
