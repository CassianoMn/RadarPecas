export const MAX_IMAGE_SIZE_BYTES = 5 * 1024 * 1024;
export const ALLOWED_IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp'] as const;

const MAX_DIMENSION_PX = 800;
const ALLOWED_DATA_URL_PREFIXES = [
  'data:image/png;base64,',
  'data:image/jpeg;base64,',
  'data:image/jpg;base64,',
  'data:image/webp;base64,',
];

function lerArquivoComoDataUrl(file: File): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = (event) => {
      const result = event.target?.result;
      if (typeof result === 'string' && result.length > 0) {
        resolve(result);
      } else {
        reject(new Error('Não foi possível ler a imagem selecionada.'));
      }
    };
    reader.onerror = () => reject(new Error('Não foi possível ler a imagem selecionada.'));
    reader.readAsDataURL(file);
  });
}

function otimizarImagemCanvas(dataUrl: string, mimeType: string): Promise<string> {
  return new Promise((resolve) => {
    let settled = false;
    const finish = (value: string) => {
      if (settled) return;
      settled = true;
      resolve(value);
    };

    try {
      const probeCanvas = document.createElement('canvas');
      if (!probeCanvas.getContext?.('2d')) {
        finish(dataUrl);
        return;
      }
    } catch {
      finish(dataUrl);
      return;
    }

    const timer = window.setTimeout(() => finish(dataUrl), 1500);
    const img = new Image();
    img.onload = () => {
      window.clearTimeout(timer);
      try {
        const naturalWidth = img.naturalWidth || img.width;
        const naturalHeight = img.naturalHeight || img.height;
        if (!naturalWidth || !naturalHeight) {
          finish(dataUrl);
          return;
        }

        const scale = Math.min(1, MAX_DIMENSION_PX / Math.max(naturalWidth, naturalHeight));
        const targetWidth = Math.max(1, Math.round(naturalWidth * scale));
        const targetHeight = Math.max(1, Math.round(naturalHeight * scale));

        const canvas = document.createElement('canvas');
        canvas.width = targetWidth;
        canvas.height = targetHeight;
        const ctx = canvas.getContext('2d');
        if (!ctx) {
          finish(dataUrl);
          return;
        }

        ctx.drawImage(img, 0, 0, targetWidth, targetHeight);

        const targetMime = mimeType === 'image/png' ? 'image/webp' : 'image/jpeg';
        const compressed = canvas.toDataURL(targetMime, 0.82);
        if (compressed && compressed.startsWith('data:image/')) {
          finish(compressed.length < dataUrl.length ? compressed : dataUrl);
          return;
        }

        const jpegFallback = canvas.toDataURL('image/jpeg', 0.82);
        finish(jpegFallback && jpegFallback.length < dataUrl.length ? jpegFallback : dataUrl);
      } catch {
        finish(dataUrl);
      }
    };
    img.onerror = () => {
      window.clearTimeout(timer);
      finish(dataUrl);
    };
    img.src = dataUrl;
  });
}

export async function processarImagemUpload(file: File): Promise<string> {
  const normalizedType = file.type.toLowerCase();
  if (!ALLOWED_IMAGE_TYPES.includes(normalizedType as (typeof ALLOWED_IMAGE_TYPES)[number])) {
    throw new Error('Formato não suportado. Envie uma imagem PNG, JPG ou WEBP.');
  }

  if (file.size > MAX_IMAGE_SIZE_BYTES) {
    throw new Error('A imagem deve ter no máximo 5MB.');
  }

  const originalDataUrl = await lerArquivoComoDataUrl(file);
  return otimizarImagemCanvas(originalDataUrl, normalizedType);
}

export function validarUrlImagemInput(url: string): string | null {
  const trimmed = url.trim();
  if (!trimmed) return null;

  if (trimmed.startsWith('/')) {
    if (/^\/seed\/[a-zA-Z0-9._-]+(\?[a-zA-Z0-9=&._-]+)?$/.test(trimmed) && !trimmed.includes('..')) {
      return null;
    }
    return 'Informe uma URL válida (https://... ou /seed/...) ou faça upload de uma imagem.';
  }

  const lower = trimmed.toLowerCase();
  if (lower.startsWith('data:')) {
    const allowedPrefix = ALLOWED_DATA_URL_PREFIXES.find((prefix) => lower.startsWith(prefix));
    if (allowedPrefix) {
      const payload = trimmed.slice(allowedPrefix.length);
      if (
        payload.length > 0 &&
        payload.length % 4 === 0 &&
        /^[A-Za-z0-9+/]+={0,2}$/.test(payload)
      ) {
        return null;
      }
    }
    return 'Formato de imagem inválido. Utilize PNG, JPG, WEBP ou uma URL HTTP(S) válida.';
  }

  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'http:' || parsed.protocol === 'https:') {
      return null;
    }
  } catch {
    // URL inválida cai na mensagem abaixo
  }

  return 'Informe uma URL válida (https://... ou /seed/...) ou faça upload de uma imagem.';
}
