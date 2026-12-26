async page=>{
 if(new URL(page.url()).origin!=='http://127.0.0.1:5228')throw Error('Unexpected preview');
 await page.setViewportSize({width:1366,height:900});
 if(!page.url().includes('live-tracking'))await page.getByRole('button',{name:'Live Tracking',exact:true}).click({timeout:8000});
 const fit=page.getByRole('button',{name:'Fit map',exact:true});
 await fit.waitFor({timeout:15000});
 for(const [width,height] of [[320,760],[360,800],[768,1024],[1920,1080],[1366,900]]){
   await page.setViewportSize({width,height});
   await fit.click({timeout:20000});
   const rect=await page.locator('.maplibregl-map').first().boundingBox();
   if(!rect || rect.height<200 || rect.width>width)throw Error('Map does not fit at '+width);
 }
 const path='http://127.0.0.1:5228/api/v1/fleet/live';
 const click=name=>page.getByRole('button',{name,exact:true}).click({timeout:20000});
 let sequence=0;
 await page.route(path,async route=>{
   const response=await route.fetch();
   const rows=await response.json();
   sequence++;
   rows.slice(0,2).forEach((row,i)=>Object.assign(row,{latitude:17.42+i*.01,longitude:78.34+i*.01+sequence*.0001,tracking_active:true,tracking_available:!i,active_trip_session_id:'isolated-'+i,connection_status:i?'offline':'online',location_freshness:i?'stale':'fresh',speed_kmh:24,heading:90,accuracy_meters:6,last_location_at:new Date().toISOString()}));
   rows[0].school_eta={eta_availability:'fresh',remaining_seconds:420};
   await route.fulfill({response,json:rows});
 });
 try{
   await click('Refresh Location');
   const pins=page.locator('button.maplibregl-marker');
   await pins.first().waitFor({timeout:15000});
   const circle=page.getByRole('button',{name:/\(Inactive\)$/}).first();
   const selectedPin=pins.filter({hasText:'Last known'}).first();
   const canvas=page.locator('.maplibregl-map');
   for(let i=0;i<2;i++){
     await fit.click();
     await circle.click();
     await page.waitForTimeout(800);
     const box=await canvas.boundingBox(), pin=await selectedPin.boundingBox();
     const school=await canvas.locator('[title]').filter({hasText:/^School$/}).first().boundingBox();
     if(Math.abs(pin.x+pin.width/2-box.x-box.width/2)>5 ||
        Math.abs(pin.y+pin.height/2-box.y-box.height/2)>5 ||
        Math.abs(pin.x+pin.width/2-school.x-school.width/2)<350)
       throw Error('Clicking the fleet circle should zoom to the bus, including repeat clicks');
   }
   await fit.click();
   await pins.filter({hasNotText:'Last known'}).first().click({timeout:20000});
   await click('Follow bus');
   await click('Refresh Location');
   await page.waitForTimeout(1900);
   const res={pins:await pins.count(),stale:await pins.filter({hasText:'Last known'}).count(),follow:await page.getByText('Stop following',{exact:true}).count(),speed:await page.getByText('24 km/h',{exact:true}).count(),requests:sequence};
   res.eta=await page.getByText('7 min',{exact:true}).count();
   await page.getByRole('combobox',{name:'Filter bus markers'}).selectOption('Online',{timeout:20000});
   await page.waitForTimeout(400);
   res.filtered=await pins.count();
   if(res.pins!==2 || res.stale!==1 || res.follow!==1 || res.speed!==1 || res.filtered!==1 || res.requests<2 || !res.eta) throw Error(JSON.stringify(res));
   await page.context().setOffline(true);
   await page.getByRole('button',{name:'Follow bus',exact:true,disabled:true}).waitFor({timeout:15000});
   if(await pins.filter({hasText:'Last known'}).count()!==1 || await page.getByText('7 min',{exact:true}).count())throw Error('Disconnected data shown as live');
   res.offline=true;
   return res;
 }finally{
   await page.context().setOffline(false);
   await page.unroute(path);
   await page.reload();
 }
}

