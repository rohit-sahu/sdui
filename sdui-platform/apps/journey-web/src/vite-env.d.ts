/// <reference types="vite/client" />

/**
 * Variables read in src/ code (through src/config/env.ts only).
 * Keep this list in sync with .env, .env.mock, .env.development,
 * .env.staging and .env.production.
 *
 * Only VITE_* variables are exposed to the browser bundle. Anything
 * secret must never use the VITE_ prefix.
 */
interface ImportMetaEnv {
    readonly VITE_API_URL?: string;
    readonly VITE_DEFAULT_PRODUCT?: string;
    readonly VITE_LOCALE?: string;
    readonly VITE_OIDC_AUTHORITY?: string;
    readonly VITE_OIDC_CLIENT_ID?: string;
}