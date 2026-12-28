import type { RendererProps } from '../../registry/types';

export function UnknownComponent({ def }: RendererProps) {
  console.warn(`[sdui] unknown component type "${def.type}" (id=${def.id})`);
  if (!import.meta.env.DEV) return null;
  return <div className="sdui-unknown" role="note">Unsupported component <code>{def.type}</code> ({def.id})</div>;
}
