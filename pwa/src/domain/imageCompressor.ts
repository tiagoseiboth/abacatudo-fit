import { sha256Hex } from './calculators';

const MAX_DIMENSION = 1600;
const JPEG_QUALITY = 0.82;

export interface CompressedImageResult {
  blob: Blob;
  sha256: string;
  sizeBytes: number;
  width: number;
  height: number;
  mimeType: 'image/jpeg';
}

function loadHtmlImage(file: Blob): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = () => {
      URL.revokeObjectURL(url);
      resolve(img);
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      reject(new Error('Não foi possível decodificar a imagem selecionada.'));
    };
    img.src = url;
  });
}

export async function compressImageToJpeg(
  file: Blob,
  maxDimension = MAX_DIMENSION,
  quality = JPEG_QUALITY,
): Promise<CompressedImageResult> {
  let srcW: number;
  let srcH: number;
  let drawSource: CanvasImageSource;
  let closeBitmap: (() => void) | null = null;

  if (typeof createImageBitmap === 'function') {
    try {
      const bitmap = await createImageBitmap(file);
      srcW = bitmap.width;
      srcH = bitmap.height;
      drawSource = bitmap;
      closeBitmap = () => bitmap.close();
    } catch {
      const img = await loadHtmlImage(file);
      srcW = img.naturalWidth || img.width;
      srcH = img.naturalHeight || img.height;
      drawSource = img;
    }
  } else {
    const img = await loadHtmlImage(file);
    srcW = img.naturalWidth || img.width;
    srcH = img.naturalHeight || img.height;
    drawSource = img;
  }

  const scale = Math.min(1, maxDimension / Math.max(srcW, srcH, 1));
  const width = Math.max(1, Math.round(srcW * scale));
  const height = Math.max(1, Math.round(srcH * scale));

  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d');
  if (!ctx) {
    closeBitmap?.();
    throw new Error('Canvas 2D indisponível para comprimir a imagem.');
  }
  ctx.fillStyle = '#FFFFFF';
  ctx.fillRect(0, 0, width, height);
  ctx.drawImage(drawSource, 0, 0, width, height);
  closeBitmap?.();

  const blob = await new Promise<Blob>((resolve, reject) => {
    canvas.toBlob(
      (result) => {
        if (result) resolve(result);
        else reject(new Error('Falha ao converter imagem para JPEG.'));
      },
      'image/jpeg',
      quality,
    );
  });

  const buf = await blob.arrayBuffer();
  const sha256 = await sha256Hex(buf);
  return {
    blob,
    sha256,
    sizeBytes: blob.size,
    width,
    height,
    mimeType: 'image/jpeg',
  };
}
