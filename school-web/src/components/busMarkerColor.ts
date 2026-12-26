// Keep the same high-contrast fill in every view as connectivity and ordering change.
const colors = ['#1759b4', '#8541b7', '#ab396e', '#b6481d', '#06726d', '#496029', '#5144bd', '#106b90'];

export function busMarkerColor(number: string) {
  let hash = 0;
  for (const char of number) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return colors[hash % colors.length];
}
