import React, {useEffect, useMemo, useRef, useState} from 'react';
import maplibre from 'maplibre-gl';
import 'maplibre-gl/dist/maplibre-gl.css';
import {useTransit} from '../store/TransitContext';
import {isFeaturePermissionActive} from '../store/featurePolicies';
import {point, routeCoordinates, type Point} from './mapData';

type Props = {selected?: string | null; onSelect?: (id:string)=>void; routeId?:string; focusRequest?:number};
const fitOptions={padding:48,maxZoom:16,duration:0};
const cityZoom=13;

export function FleetMap(props:Props) {
  const {featurePolicies} = useTransit();
  if (!isFeaturePermissionActive(featurePolicies,'schoolDashboard','liveTracking','schoolDashboard') ||
      !isFeaturePermissionActive(featurePolicies,'liveGps','schoolDashboardLiveMap','schoolDashboard'))
    return <p>Map disabled by school policy</p>;
  return <Geography {...props}/>;
}

function Geography({selected,onSelect,routeId,focusRequest=0}:Props) {
  const {raw,preferences,buses,isEffectivelyOffline} = useTransit();
  const container = useRef<HTMLDivElement>(null);
  const [map,setMap] = useState<maplibre.Map>();
  const [error,setError] = useState('');
  const [attempt,retry] = useState(0);
  const [follow,setFollow] = useState(false);
  const [filter,setFilter] = useState('');
  const fit = useRef(()=>{});
  const fitted = useRef('');
  const lastFocus=useRef(0);
  const busMarkers = useRef(new Map<string,maplibre.Marker>());
  const env = (import.meta as any).env;
  const style = preferences.darkMode ? env.VITE_MAP_STYLE_DARK || 'https://tiles.openfreemap.org/styles/dark'
    : env.VITE_MAP_STYLE || 'https://tiles.openfreemap.org/styles/liberty';

  const session = raw?.trip_sessions?.find((s:any)=>s.bus_id===selected && s.status==='ongoing');
  const route = routeId ?? session?.route_id ?? raw?.trip_templates?.find((t:any)=>t.id===session?.trip_template_id)?.route_id;
  const {bounds,school,line,stops,vehicles}=useMemo(()=>{
    const bounds=new maplibre.LngLatBounds();
    const locate=(row:any)=>{
      const pos=point(row);
      if(pos)bounds.extend(pos);
      return pos;
    };
    const school=locate(raw?.school);
    const line=routeCoordinates(route && raw?.routes?.find((r:any)=>r.id===route)?.geometry);
    line.forEach(p=>bounds.extend(p));
    const stops=[];
    if(route){
      const byId=new Map<string,any>(raw?.stops?.map((s:any)=>[s.id,s]));
      for(const link of raw?.route_stops ?? []){
        if(link.route_id!==route || !link.is_active)continue;
        const stop=byId.get(link.stop_id);
        stops.push({pos:locate(stop),label:String(link.stop_sequence),name:stop?.stop_name});
      }
    }
    const vehicles=[];
    if(!routeId){
      const fixes=new Map<string,any>(raw?.liveFleet?.map((f:any)=>[f.id ?? f.bus_id,f]));
      for(const bus of buses){
        const row=fixes.get(bus.id);
        if(!row || (filter && bus.status!==filter))continue;
        const pos=locate(row);
        if(pos)vehicles.push({bus,row,pos});
      }
    }
    return {bounds,school,line,stops,vehicles};
  },[raw,route,routeId,buses,filter]);
  const hasPositions=!bounds.isEmpty();
  const viewKey=[selected,route,filter,school?.join(','),!school && vehicles.length>0,!school && line.length>0].join('/');
  const fix=vehicles.find(({bus})=>bus.id===selected);
  const current=!isEffectivelyOffline && fix?.row.tracking_available && fix.row.connection_status==='online' ? fix.pos : null;

  useEffect(()=>{
    setError('');
    // The regional fallback is just a viewport. Only verified positions get markers.
    const camera=school && !routeId ? {center:school,zoom:cityZoom}
      : hasPositions ? {bounds,fitBoundsOptions:fitOptions}
      : {center:[79,22] as Point,zoom:4};
    fitted.current=hasPositions ? viewKey : '';
    let instance:maplibre.Map;
    try {
      instance = new maplibre.Map({container:container.current!,style,...camera,attributionControl:{compact:true,
        customAttribution:'OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors'}});
    } catch {
      setError('Map unavailable. Check WebGL support.');
      return;
    }
    instance.addControl(new maplibre.NavigationControl({showCompass:false}));
    instance.on('dragstart',()=>setFollow(false));
    instance.on('error',()=>setError('Some map data could not load.'));
    instance.once('style.load',()=>setMap(instance));
    const resize = new ResizeObserver(()=>instance.resize());
    resize.observe(container.current!);
    return ()=>{
      resize.disconnect();
      busMarkers.current.forEach(marker=>marker.remove());
      busMarkers.current.clear();
      instance.remove();
      setMap(undefined);
    };
  },[style,attempt]);

  useEffect(()=>{
    if (!map || map.getContainer()!==container.current) return;
    const focusing=focusRequest!==lastFocus.current;
    if(focusing && filter && !fix){
      setFilter('');
      return;
    }
    const markers:maplibre.Marker[]=[];
    const hidden = new Set(busMarkers.current.keys());
    const animations = new Set<number>();
    const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    function marker(pos:Point|null,label:string,title:string,color:string,id?:string,trip?:string,heading?:number) {
      if(!pos)return;
      const previous=id ? busMarkers.current.get(id) : undefined;
      const el=previous?.getElement() ?? document.createElement(id?'button':'span');
      el.textContent=label;
      el.title=title;
      el.setAttribute('aria-label',title);
      if(!previous)el.className='rounded-full border-2 border-white text-white font-bold px-2 py-1 shadow-md focus-visible:outline-4 focus-visible:outline-primary';
      el.style.backgroundColor=color;
      if(id){
        el.prepend('🚌 ');
        if(trip && heading!=null && Number.isFinite(heading)){
          const direction=document.createElement('span');
          direction.textContent='↑';
          direction.style.display='inline-block';
          direction.style.transform='rotate('+heading+'deg)';
          el.append(' ',direction);
          el.setAttribute('aria-label',title+' · heading '+Math.round(heading)+' degrees');
        }
        el.setAttribute('type','button');
        el.style.minHeight='36px';
        el.onclick=()=>onSelect?.(id);
        el.style.boxShadow=id===selected?'0 0 0 3px #0f3554':'';
        hidden.delete(id);
        const pin=previous ?? new maplibre.Marker({element:el}).setLngLat(pos).addTo(map!);
        busMarkers.current.set(id,pin);
        const from=pin.getLngLat();
        const target=maplibre.LngLat.convert(pos);
        const distance=from.distanceTo(target);
        if(trip && el.dataset.trip===trip && !reduceMotion && distance>0 && distance<500){
          const start=performance.now();
          const move=(now:number)=>{
            const t=Math.min(1,Math.max(0,(now-start)/500));
            pin.setLngLat([from.lng+(target.lng-from.lng)*t,from.lat+(target.lat-from.lat)*t]);
            if(t<1)animations.add(requestAnimationFrame(move));
          };
          animations.add(requestAnimationFrame(move));
        }else pin.setLngLat(pos);
        el.dataset.trip=trip ?? '';
        return;
      }
      const pin=new maplibre.Marker({element:el}).setLngLat(pos)
        .setPopup(new maplibre.Popup({offset:18}).setText(title)).addTo(map!);
      markers.push(pin);
    }
    marker(school,'School',raw?.school?.school_name || 'School','#0f3554');
    const data={type:'FeatureCollection' as const,features:line.length ?
      [{type:'Feature' as const,properties:{},geometry:{type:'LineString' as const,coordinates:line}}]:[]};
    const source=map.getSource<maplibre.GeoJSONSource>('school-route');
    if(source)source.setData(data);
    else{
      map.addSource('school-route',{type:'geojson',data});
      map.addLayer({id:'school-route',type:'line',source:'school-route',paint:{'line-color':'#2979ff','line-width':5}});
    }
    for(const stop of stops)marker(stop.pos,stop.label,stop.name,'#574499');
    for(const {bus,row,pos} of vehicles){
      const fresh=!isEffectivelyOffline && row.tracking_available && bus.status==='Online';
      marker(pos,bus.number+(fresh?'':' · Last known'),bus.number+' · '+bus.status+' · '+bus.lastPing,
        fresh?'#066249':bus.status==='Inactive'?'#475569':'#943d14',bus.id,fresh?row.active_trip_session_id:undefined,row.heading);
    }
    for(const id of hidden){
      busMarkers.current.get(id)?.remove();
      busMarkers.current.delete(id);
    }
    fit.current=()=>{
      if(school && !routeId && !vehicles.length && !line.length && !stops.length)
        map.jumpTo({center:school,zoom:cityZoom});
      else if(hasPositions)map.fitBounds(bounds,fitOptions);
    };
    // A deliberate selection can refocus the same bus. GPS refreshes must preserve manual zoom.
    if(focusing){
      lastFocus.current=focusRequest;
      fitted.current=viewKey;
      if(fix)map.easeTo({center:fix.pos,zoom:Math.max(16,map.getZoom()),duration:reduceMotion?0:450});
      if(!current)setFollow(false);
    }
    else if(!hasPositions)fitted.current='';
    else if(viewKey!==fitted.current){
      if(!follow){
        if(!fitted.current && school && !routeId)map.jumpTo({center:school,zoom:cityZoom});
        else fit.current();
      }
      fitted.current=viewKey;
    }
    if(!focusing && follow && current)map.easeTo({center:current,duration:reduceMotion?0:400});
    if(follow && !current)setFollow(false);
    return ()=>{
      animations.forEach(cancelAnimationFrame);
      markers.forEach(m=>m.remove());
    };
  },[map,raw,selected,filter,follow,route,routeId,buses,onSelect,isEffectivelyOffline,focusRequest]);

  const button='rounded bg-surface text-on-surface px-2 min-h-10 shadow disabled:opacity-60 focus-visible:ring-2 focus-visible:ring-primary';
  return <>
    <div ref={container} style={{position:'absolute',inset:0}} aria-label="School transport map"/>
    <div className="absolute top-2 left-2 right-12 flex flex-wrap gap-1 text-sm">
      <button type="button" className={button} disabled={!map || !hasPositions} onClick={()=>{setFollow(false);fit.current()}}>Fit map</button>
      <button type="button" className={button} disabled={!school || !map} onClick={()=>{setFollow(false);if(school)map?.flyTo({center:school,zoom:cityZoom})}}>School</button>
      {!routeId && <>
        <select className={button} aria-label="Filter bus markers" value={filter} onChange={e=>{setFollow(false);setFilter(e.target.value)}}>
          <option value="">All buses</option>{Array.from(new Set(buses.map(b=>b.status))).map(s=><option key={s}>{s}</option>)}
        </select>
        <button type="button" className={button} disabled={!current && !follow} aria-pressed={follow} onClick={()=>{setFilter('');setFollow(!follow)}}>{follow?'Stop following':'Follow bus'}</button>
      </>}
      {(error || !map || !hasPositions) &&
        <span role="status" className={button}>{error||(!map?'Loading map…':'No school or bus location available')}
          {error && <button className="ml-2 underline" type="button" onClick={()=>retry(n=>n+1)}>Retry</button>}
        </span>}
    </div>
  </>;
}
