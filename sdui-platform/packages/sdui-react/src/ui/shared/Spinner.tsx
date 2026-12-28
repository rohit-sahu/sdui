import { cx } from '../../utils';

export function Spinner({ size = 'md', label = 'Loading' }: { size?: 'sm' | 'md' | 'lg'; label?: string }) {
  return <span className={cx('sdui-spinner', `sdui-spinner--${size}`)} role="status" aria-label={label} />;
}
