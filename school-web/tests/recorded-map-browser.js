async page=>{
  const origin='http://127.0.0.1:5228';
  if(new URL(page.url()).origin!==origin)throw Error('Isolated preview only');
  const path=origin+'/api/v1/me/snapshot';
  const click=name=>page.getByRole('button',{name,exact:true}).first().click({timeout:20000});
  await page.route(path,async route=>{
    const response=await route.fetch();
    const data=await response.json();
    const trip=data.trip_templates.find(t=>t.is_active);
    Object.assign(trip,{route_id:'test-route',route_recorded:true,trip_name:'Recorded map check'});
    const coordinates=[[78.331,17.417],[78.333,17.422],[78.337,17.424],[78.341,17.426],[78.348,17.426]];
    data.routes.push({id:trip.route_id,route_name:'Test line',is_active:true,distance_m:2300,geometry:{type:'LineString',coordinates}});
    for(const [i,index] of [0,4].entries()){
      const [longitude,latitude]=coordinates[index];
      data.stops.push({id:'marked-'+i,stop_name:'Marked '+i,longitude,latitude,is_active:true});
      data.route_stops.push({id:'link-'+i,route_id:trip.route_id,stop_id:'marked-'+i,stop_sequence:i+1,is_active:true});
    }
    await route.fulfill({response,json:data});
  });
  try{
    await page.setViewportSize({width:1920,height:1080});
    await page.reload();
    await click('Trips');
    const row=page.getByRole('row').filter({hasText:'Recorded map check'}).first();
    await row.locator('summary').click({timeout:20000});
    await row.getByRole('button',{name:'View map'}).click({timeout:7000});
    await click('Fit map');
    const map=page.locator('.maplibregl-map');
    const pins=map.locator('.maplibregl-marker');
    await map.locator('[title="Marked 0"]').click({timeout:15000});
    if(await pins.count()!==3)throw Error('Expected only school and two marked stops');
    await page.locator('.maplibregl-popup-close-button').click();
    await page.waitForTimeout(1700);
    await map.screenshot({path:'.playwright-cli/recorded-map.png'});
    const center=await map.boundingBox();
    const x=center.x+center.width/2,y=center.y+center.height/2;
    const before=await pins.first().boundingBox();
    await page.mouse.move(x,y);
    await page.mouse.down();
    await page.mouse.move(x+65,y+20,{steps:8});
    await page.mouse.up();
    await page.waitForTimeout(500);
    const after=await pins.first().boundingBox();
    if(Math.abs(before.x-after.x)<20)throw Error('Map did not pan');
    return {markers:await pins.count(),panned:true,width:center.width};
  }finally{
    await page.unroute(path);
    await page.reload();
  }
}
