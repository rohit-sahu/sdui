// One broken component never breaks the whole screen.
import { Component, type ReactNode } from 'react';

export class ComponentErrorBoundary extends Component<{ componentId: string; children: ReactNode }, { failed: boolean }> {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  componentDidCatch(err: unknown) { console.error(`[sdui] component "${this.props.componentId}" crashed`, err); }
  render() {
    return this.state.failed
      ? <div className="sdui-unknown" role="note">This section is temporarily unavailable.</div>
      : this.props.children;
  }
}
