export type StopChoice = {
  stopId: string;
  tripTemplateId: string;
  routeId: string;
  stop: string;
  label: string;
};

export function studentStopChoices(data: any, tripId: string): StopChoice[] {
  if (!data || !tripId) return [];
  const templates = data.trip_templates.filter((t: any) => t.is_active && t.route_recorded && t.id===tripId);
  const stops = new Map<string, string>(data.stops.filter((s: any) => s.is_active !== false)
    .map((s: any) => [s.id, s.stop_name]));
  const choices: StopChoice[] = [];
  for (const trip of templates) {
    if (!data.routes.some((r: any) => r.id === trip.route_id && r.is_active !== false)) continue;
    const routeStops = data.route_stops
      .filter((r: any) => r.is_active && r.route_id === trip.route_id && stops.has(r.stop_id))
      .sort((a: any, b: any) => a.stop_sequence - b.stop_sequence);
    for (const point of routeStops) {
      const stop = stops.get(point.stop_id)!;
      const suffix = templates.length > 1 ? ` · ${trip.trip_name} (${trip.trip_type})` : '';
      choices.push({ stopId: point.id, tripTemplateId: trip.id, routeId: trip.route_id,
        stop, label: `${point.stop_sequence}. ${stop}${suffix}` });
    }
  }
  return choices;
}
