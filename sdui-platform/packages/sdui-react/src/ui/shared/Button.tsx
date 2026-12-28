import type { ButtonHTMLAttributes } from 'react';
import { cx } from '../../utils';
import { Spinner } from './Spinner';

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: 'primary' | 'secondary' | 'tertiary' | 'danger' | 'link';
  size?: 'sm' | 'md' | 'lg';
  loading?: boolean;
}

export function Button({ variant = 'primary', size = 'md', loading, className, children, disabled, ...rest }: ButtonProps) {
  return (
    <button type="button" {...rest}
      className={cx('sdui-btn', `sdui-btn--${variant}`, `sdui-btn--${size}`, className)}
      disabled={disabled || loading} aria-busy={loading || undefined}>
      {loading && <Spinner size="sm" />}
      {children}
    </button>
  );
}
