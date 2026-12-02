// @created 2026-12-01
// @description 提供支持键盘和辅助技术的开关控件。
// @author yunhungo
import styles from './Toggle.module.scss';

interface Props {
  checked: boolean;
  label: string;
  disabled?: boolean;
  onChange: (value: boolean) => void;
}

export function Toggle({ checked, label, disabled, onChange }: Props) {
  return (
    <button type='button' role='switch' aria-label={label} aria-checked={checked}
      disabled={disabled} className={styles.button} onClick={() => onChange(!checked)}>
      <span className={styles.track} />
    </button>
  );
}
