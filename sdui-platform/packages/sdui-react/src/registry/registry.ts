import type { ComponentType } from 'react';
import type { RendererProps } from './types';
import { UnknownComponent } from '../ui/fallback/UnknownComponent';

const registry = new Map<string, ComponentType<RendererProps>>();
export const registerComponent = (type: string, c: ComponentType<RendererProps>) => { registry.set(type, c); };
export const registerComponents = (m: Record<string, ComponentType<RendererProps>>) =>
  Object.entries(m).forEach(([k, c]) => registry.set(k, c));
export const resolveComponent = (type: string) => registry.get(type) ?? UnknownComponent;
/** Sent to backend so it can downgrade screens for old clients */
export const getCapabilities = () => [...registry.keys()];
