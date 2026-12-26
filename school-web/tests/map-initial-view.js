async page=>{
  if(new URL(page.url()).origin!=='http://127.0.0.1:5228')throw Error('Use the isolated school preview');
  const results=[];
  for(const [width,height] of [[1366,900],[360,800]]){
    await page.setViewportSize({width,height});
    const levels=[];
    const tiles=/^https:\/\/tiles\.openfreemap\.org\/.*\/(\d+)\/\d+\/\d+(?:\.pbf)?(?:\?.*)?$/;
    const intercept=async route=>{
      const zoom=Number(route.request().url().match(tiles)[1]);
      levels.push(zoom);
      await route.continue();
    };
    await page.route(tiles,intercept);
    try{
      await page.reload({waitUntil:'domcontentloaded'});
      await page.getByRole('button',{name:'Fit map',exact:true}).first().waitFor({timeout:30000});
      await page.locator('.maplibregl-marker').first().waitFor({timeout:45000});
      await page.waitForTimeout(1200);
      results.push({width,firstZoom:levels[0],requests:levels.length});
    }finally{await page.unroute(tiles,intercept)}
  }
  if(results.some(r=>!r.requests || r.firstZoom!==13))throw Error('Expected city tiles first '+JSON.stringify(results));
  return results;
}
