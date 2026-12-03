export interface ApiResponse<T> {
  success: boolean;
  message: string;
  data?: T | null;
  errors?: string[] | Record<string, string[]> | null;
}

export class ApiError extends Error {
  status: number;
  errors: string[];

  constructor(message: string, status: number, errors: string[] = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.errors = errors;
  }
}

const rawBaseUrl = import.meta.env.VITE_API_BASE_URL?.trim().replace(/\/+$/, '');
const BASE_URL = rawBaseUrl || 'http://localhost:5150/api';

const TOKEN_KEY = 'radarpecas:token';

export function getToken(): string | null {
  try {
    const persisted = localStorage.getItem(TOKEN_KEY);
    if (persisted) return persisted;
  } catch {
    // storage indisponível (aba anônima restrita / iframe sandbox)
  }
  try {
    const session = sessionStorage.getItem(TOKEN_KEY);
    if (session) return session;
  } catch {
    // storage indisponível
  }
  return null;
}

export function setToken(token: string | null, remember = true): void {
  try {
    if (!token) {
      localStorage.removeItem(TOKEN_KEY);
      sessionStorage.removeItem(TOKEN_KEY);
      return;
    }
    if (remember) {
      localStorage.setItem(TOKEN_KEY, token);
      sessionStorage.removeItem(TOKEN_KEY);
    } else {
      sessionStorage.setItem(TOKEN_KEY, token);
      localStorage.removeItem(TOKEN_KEY);
    }
  } catch {
    // ignora indisponibilidade de storage
  }
}

function toMessage(status: number, fallback: string): string {
  if (status === 401) return 'Sessão expirada. Entre de novo.';
  if (status === 403) return 'Você não tem acesso a isso.';
  if (status === 404) return 'Não encontrado.';
  if (status >= 500) return 'Erro no servidor. Tente de novo.';
  return fallback;
}

function normalizeErrors(raw: ApiResponse<unknown>['errors']): string[] {
  if (Array.isArray(raw)) return raw.filter((e): e is string => typeof e === 'string');
  if (raw && typeof raw === 'object') {
    return Object.values(raw).flat().filter((e): e is string => typeof e === 'string');
  }
  return [];
}

function isBodyWithOwnContentType(body: RequestInit['body']): boolean {
  return (
    (typeof FormData !== 'undefined' && body instanceof FormData) ||
    (typeof Blob !== 'undefined' && body instanceof Blob) ||
    (typeof URLSearchParams !== 'undefined' && body instanceof URLSearchParams)
  );
}

export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers);
  if (!headers.has('Content-Type') && options.body && !isBodyWithOwnContentType(options.body)) {
    headers.set('Content-Type', 'application/json');
  }
  const token = getToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const fetchOptions: RequestInit = { ...options, headers };
  if (token && fetchOptions.cache === undefined) {
    fetchOptions.cache = 'no-store';
  }

  const res = await fetch(`${BASE_URL}${path}`, fetchOptions);
  const isJson = res.headers.get('content-type')?.includes('json');

  if (!isJson || res.status === 204) {
    if (!res.ok) throw new ApiError(toMessage(res.status, 'Erro inesperado.'), res.status);
    return undefined as T;
  }

  let body: ApiResponse<T>;
  try {
    body = (await res.json()) as ApiResponse<T>;
  } catch {
    throw new ApiError(toMessage(res.status, 'Resposta inválida do servidor.'), res.status);
  }

  if (!res.ok || body.success === false) {
    throw new ApiError(
      body.message || toMessage(res.status, 'Erro inesperado.'),
      res.status,
      normalizeErrors(body.errors),
    );
  }

  return (body.data ?? undefined) as T;
}
