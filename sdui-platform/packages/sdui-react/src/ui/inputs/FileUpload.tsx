import { useState } from 'react';
import type { FileMeta } from '../../schema/types';
import type { RendererProps } from '../../registry/types';
import { useRuntime } from '../../runtime/RuntimeContext';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { Button } from '../shared/Button';
import { Spinner } from '../shared/Spinner';
import { fieldId, matchesAccept } from '../../utils';

export function FileUpload(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const runtime = useRuntime();
  const { accept, multiple, maxSizeMb, maxFiles, documentType, capture } = p.def.props ?? {};
  const files: FileMeta[] = Array.isArray(p.value) ? p.value : p.value ? [p.value] : [];
  const [busy, setBusy] = useState(false);
  const [localErr, setLocalErr] = useState<string>();

  const onSelect = async (list: FileList | null) => {
    if (!list?.length) return;
    setLocalErr(undefined);
    const chosen = Array.from(list);
    if (maxSizeMb && chosen.some((f) => f.size > maxSizeMb * 1024 * 1024))
      return setLocalErr(p.t({ key: 'validation.fileSize', default: 'File must be smaller than {max} MB', params: { max: maxSizeMb } }));
    if (accept && chosen.some((f) => !matchesAccept(f, accept)))
      return setLocalErr(p.t({ key: 'validation.fileType', default: 'This file type is not allowed' }));
    setBusy(true);
    try {
      const uploaded = await Promise.all(chosen.map((f) => runtime.upload(f, documentType)));
      p.onChange(multiple ? [...files, ...uploaded].slice(0, maxFiles ?? Infinity) : uploaded[0]);
    } catch {
      setLocalErr(p.t({ key: 'error.upload', default: 'Upload failed. Please try again.' }));
    } finally {
      setBusy(false);
      p.onBlur();
    }
  };

  const remove = (i: number) => {
    const next = files.filter((_, idx) => idx !== i);
    p.onChange(multiple ? next : undefined);
  };

  return (
    <FieldWrapper id={id} field={p} error={localErr ?? p.error}>
      {!p.readOnly && (
        <label className="sdui-dropzone">
          <input type="file" {...controlA11y(p, id)} className="sdui-visually-hidden" accept={accept} multiple={!!multiple}
            capture={capture} disabled={p.disabled || busy}
            onChange={(e) => { void onSelect(e.target.files); e.target.value = ''; }} />
          {busy ? <Spinner size="sm" /> : <span>{p.placeholder ?? p.t({ key: 'file.choose', default: 'Choose a file or drag it here' })}</span>}
        </label>
      )}
      {!!files.length && (
        <ul className="sdui-file-list">
          {files.map((f, i) => (
            <li key={f.id ?? i}>
              <span>{f.name} <small>({Math.ceil(f.size / 1024)} KB)</small></span>
              {!p.readOnly && (
                <Button variant="link" aria-label={p.t({ key: 'file.remove', default: 'Remove {n}', params: { n: f.name } })} onClick={() => remove(i)}>✕</Button>
              )}
            </li>
          ))}
        </ul>
      )}
    </FieldWrapper>
  );
}
