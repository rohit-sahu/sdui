import { useEffect, useRef } from 'react';
import { Button } from './Button';

export function ConfirmDialog({ open, title, message, okLabel, cancelLabel, onClose }: {
  open: boolean; title: string; message: string; okLabel: string; cancelLabel: string; onClose(ok: boolean): void;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const d = ref.current;
    if (!d) return;
    if (open && !d.open) d.showModal();
    if (!open && d.open) d.close();
  }, [open]);
  return (
    <dialog ref={ref} className="sdui-dialog" aria-labelledby="sdui-dialog-title"
      onCancel={(e) => { e.preventDefault(); onClose(false); }}>
      <h2 id="sdui-dialog-title">{title}</h2>
      <p>{message}</p>
      <div className="sdui-actions">
        <Button variant="secondary" onClick={() => onClose(false)}>{cancelLabel}</Button>
        <Button onClick={() => onClose(true)}>{okLabel}</Button>
      </div>
    </dialog>
  );
}
