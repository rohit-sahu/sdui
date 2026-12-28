const MODES = ['mock', 'development', 'staging', 'production'] as const;
export type AppEnv = (typeof MODES)[number];

function load() {
    const env = import.meta.env.MODE as AppEnv;
    if (!MODES.includes(env)) {
        throw new Error(`Unknown mode "${env}". Use one of: ${MODES.join(', ')}`);
    }
    if (env === 'mock' && import.meta.env.PROD) {
        throw new Error('Mock mode cannot be used in a production build');
    }
    return {
        env,
        useMock: env === 'mock',
        apiUrl: import.meta.env.VITE_API_URL ?? '',
        oidcAuthority: import.meta.env.VITE_OIDC_AUTHORITY ?? '',
        oidcClientId: import.meta.env.VITE_OIDC_CLIENT_ID ?? 'sdui-web',
        defaultProduct: import.meta.env.VITE_DEFAULT_PRODUCT ?? 'PERSONAL_LOAN',
        locale: import.meta.env.VITE_LOCALE ?? 'en-IN',
    } as const;
}
export const config = load();