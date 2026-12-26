export type Point = [number, number];
function number(value: unknown) {
  return typeof value === 'number' || (typeof value === 'string' && value.trim()) ? Number(value) : NaN;
}
export function point(row?: {longitude?: unknown; latitude?: unknown}): Point | null {
  const lon = number(row?.longitude), lat = number(row?.latitude);
  return Math.abs(lon) <= 180 && Math.abs(lat) <= 90 ? [lon, lat] : null;
}
export function routeCoordinates(geometry: any): Point[] {
  const line = geometry?.coordinates;
  return geometry?.type === 'LineString' && Array.isArray(line) && line.length >= 2 &&
    line.every(p => Array.isArray(p) && p.length === 2 && p.every(Number.isFinite) &&
      point({longitude:p[0], latitude:p[1]})) ? line : [];
}
