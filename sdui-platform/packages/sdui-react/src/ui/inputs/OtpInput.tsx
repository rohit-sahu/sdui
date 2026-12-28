import { useEffect, useState, type CSSProperties } from 'react';
import type { ActionDef } from '../../schema/types';
import type { RendererProps } from '../../registry/types';
import { useRuntime } from '../../runtime/RuntimeContext';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { Button } from '../shared/Button';
import { fieldId } from '../../utils';

export function OtpInput(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const runtime = useRuntime();
  const length = Number(p.def.props?.length ?? 6);
  const resend = p.def.props?.resendAction as ActionDef | undefined;
  const cooldown = Number(p.def.props?.resendAfterSec ?? 30);
  const [left, setLeft] = useState(cooldown);

  useEffect(() => {
    if (left <= 0) return;
    const h = setTimeout(() => setLeft((l) => l - 1), 1000);
    return () => clearTimeout(h);
  }, [left]);

  return (
    <FieldWrapper id={id} field={p}>
      <input {...controlA11y(p, id)} className="sdui-input sdui-otp" style={{ '--otp-len': length } as CSSProperties}
        inputMode="numeric" autoComplete="one-time-code" maxLength={length}
        value={p.value ?? ''} disabled={p.disabled} readOnly={p.readOnly}
        onChange={(e) => p.onChange(e.target.value.replace(/\D/g, '').slice(0, length) || undefined)} onBlur={p.onBlur} />
      {resend && (
        <Button variant="link" disabled={left > 0} onClick={() => { void runtime.dispatch(resend); setLeft(cooldown); }}>
          {left > 0
            ? p.t({ key: 'otp.resendIn', default: 'Resend in {s}s', params: { s: left } })
            : p.t(resend.label ?? { key: 'otp.resend', default: 'Resend OTP' })}
        </Button>
      )}
    </FieldWrapper>
  );
}
