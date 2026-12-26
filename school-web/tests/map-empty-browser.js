async page=>{
  const origin='http://127.0.0.1:5228';
  if(new URL(page.url()).origin!==origin)throw Error('Isolated preview only');
  const snapshot=origin+'/api/v1/me/snapshot';
  const fleet=origin+'/api/v1/fleet/live';
  let empty=true;
  await page.route(snapshot,async route=>{
    const response=await route.fetch();
    const data=await response.json();
    if(empty)Object.assign(data.school,{latitude:null,longitude:null});
    await route.fulfill({response,json:data});
  });
  await page.route(fleet,route=>route.fulfill({json:[]}));
  try{
    await page.setViewportSize({width:1366,height:768});
    await page.reload({waitUntil:'domcontentloaded'});
    const button=name=>page.getByRole('button',{name,exact:true}).first();
    await button('Fit map').waitFor({timeout:25000});
    const canvas=page.locator('.maplibregl-canvas');
    await canvas.waitFor({timeout:12000});
    const original=await canvas.elementHandle();
    await button('Zoom in').click({timeout:15000});
    if(await page.locator('.maplibregl-marker').count() || await button('School').isEnabled())
      throw Error('Empty map shows an unverified position');
    await page.setViewportSize({width:360,height:800});
    await button('Zoom out').click({timeout:15000});
    await page.waitForTimeout(1500);
    await page.locator('.maplibregl-map').screenshot({path:'.playwright-cli/no-positions.png'});
    empty=false;
    await button('Refresh').click({timeout:15000});
    await page.locator('.maplibregl-marker').first().waitFor({timeout:20000});
    if(!await original.evaluate(el=>el.isConnected))throw Error('Map was recreated');
    return 'Base map visible, zoom works, school appears on refresh without reloading';
  }finally{
    await page.unroute(snapshot);
    await page.unroute(fleet);
  }
}
