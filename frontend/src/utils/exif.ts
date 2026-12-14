/**
 * Pure TypeScript JPEG EXIF GPS extractor (reads APP1 -> TIFF -> GPS IFD coordinates).
 * Returns null if the file is not a JPEG or has no embedded GPS metadata.
 */
export async function extractGpsFromImage(file: File): Promise<{ lat: number; lng: number } | null> {
  if (!file.type.includes('jpeg') && !file.name.toLowerCase().endsWith('.jpg') && !file.name.toLowerCase().endsWith('.jpeg')) {
    return null;
  }
  const buffer = await file.slice(0, 131072).arrayBuffer();
  const view = new DataView(buffer);
  if (view.byteLength < 12 || view.getUint16(0, false) !== 0xffd8) {
    return null;
  }

  let offset = 2;
  while (offset + 4 < view.byteLength) {
    const marker = view.getUint16(offset, false);
    offset += 2;
    if (marker === 0xffe1) {
      // APP1 Exif header
      if (offset + 8 >= view.byteLength) return null;
      const exifHeader =
        view.getUint32(offset + 2, false) === 0x45786966 && view.getUint16(offset + 6, false) === 0x0000;
      if (!exifHeader) return null;
      return parseTiffForGps(view, offset + 8);
    }
    if ((marker & 0xff00) !== 0xff00 || offset + 2 > view.byteLength) break;
    const size = view.getUint16(offset, false);
    offset += size;
  }
  return null;
}

function parseTiffForGps(view: DataView, tiffStart: number): { lat: number; lng: number } | null {
  if (tiffStart + 8 > view.byteLength) return null;
  const littleEndian = view.getUint16(tiffStart, false) === 0x4949;
  const ifd0Offset = view.getUint32(tiffStart + 4, littleEndian);
  const ifd0Start = tiffStart + ifd0Offset;
  if (ifd0Start + 2 > view.byteLength) return null;

  const entries = view.getUint16(ifd0Start, littleEndian);
  let gpsIfdPointer: number | null = null;
  for (let i = 0; i < entries; i++) {
    const entryOffset = ifd0Start + 2 + i * 12;
    if (entryOffset + 12 > view.byteLength) break;
    const tag = view.getUint16(entryOffset, littleEndian);
    if (tag === 0x8825) {
      gpsIfdPointer = view.getUint32(entryOffset + 8, littleEndian);
      break;
    }
  }
  if (gpsIfdPointer === null) return null;

  const gpsStart = tiffStart + gpsIfdPointer;
  if (gpsStart + 2 > view.byteLength) return null;
  const gpsEntries = view.getUint16(gpsStart, littleEndian);

  let latRef = 'N';
  let lngRef = 'E';
  let latVal: number | null = null;
  let lngVal: number | null = null;

  for (let i = 0; i < gpsEntries; i++) {
    const entryOffset = gpsStart + 2 + i * 12;
    if (entryOffset + 12 > view.byteLength) break;
    const tag = view.getUint16(entryOffset, littleEndian);
    if (tag === 1) {
      latRef = String.fromCharCode(view.getUint8(entryOffset + 8));
    } else if (tag === 3) {
      lngRef = String.fromCharCode(view.getUint8(entryOffset + 8));
    } else if (tag === 2) {
      const valOffset = tiffStart + view.getUint32(entryOffset + 8, littleEndian);
      latVal = readDmsRational(view, valOffset, littleEndian);
    } else if (tag === 4) {
      const valOffset = tiffStart + view.getUint32(entryOffset + 8, littleEndian);
      lngVal = readDmsRational(view, valOffset, littleEndian);
    }
  }

  if (latVal === null || lngVal === null || Number.isNaN(latVal) || Number.isNaN(lngVal)) {
    return null;
  }
  const lat = latRef === 'S' ? -latVal : latVal;
  const lng = lngRef === 'W' ? -lngVal : lngVal;
  return { lat: Number(lat.toFixed(6)), lng: Number(lng.toFixed(6)) };
}

function readDmsRational(view: DataView, offset: number, littleEndian: boolean): number | null {
  if (offset + 24 > view.byteLength) return null;
  const deg = readRational(view, offset, littleEndian);
  const min = readRational(view, offset + 8, littleEndian);
  const sec = readRational(view, offset + 16, littleEndian);
  if (deg === null || min === null || sec === null) return null;
  return deg + min / 60 + sec / 3600;
}

function readRational(view: DataView, offset: number, littleEndian: boolean): number | null {
  const num = view.getUint32(offset, littleEndian);
  const den = view.getUint32(offset + 4, littleEndian);
  return den === 0 ? null : num / den;
}
