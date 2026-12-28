export function Tooltip({ text }: { text: string }) {
  return (
    <span className="sdui-tooltip" tabIndex={0} aria-label={text}>
      <span aria-hidden="true">ⓘ</span>
      <span role="tooltip" className="sdui-tooltip__bubble">{text}</span>
    </span>
  );
}
