const repo = "3fire1v1-a11y/Helium-Textures";
const releases = "https://github.com/" + repo + "/releases";
const api = "https://api.github.com/repos/" + repo + "/releases?per_page=100";
const hex = s => Uint8Array.from(s.match(/../g), b => parseInt(b, 16));
const row = (...components) => [{type: 1, components}];
const link = (label, url) => ({type: 2, style: 5, label, url});
const message = content => Response.json({type: 4, data: {flags: 64, content}});

export function options(rows) {
  const versions = new Map();
  for (const release of rows) {
    if (release.draft || release.prerelease) continue;
    for (const asset of release.assets || []) {
      const match = /^Helium-Textures-(\d+\.\d+\.\d+)-fabric-(\d+\.\d+(?:\.\d+)?)\.jar$/.exec(asset.name);
      if (!match || !/^sha256:[a-f0-9]{64}$/.test(asset.digest)) continue;
      const [, version, game] = match;
      if (release.tag_name !== "v"+version ||
          asset.browser_download_url !== releases+"/download/v"+version+"/"+asset.name) continue;
      const value = [game, version, asset.digest.slice(7)].join("|");
      const rank = version.split(".").map(x => x.padStart(12,"0")).join(".");
      if (value.length <= 100 && (!versions.has(game) || versions.get(game).rank < rank))
        versions.set(game,{rank, value, version});
    }
  }
  return [...versions].slice(0,25).map(([game, item]) => ({
    label: "Minecraft "+game, description: "Fabric · Helium "+item.version, value: item.value
  }));
}

async function picker(event) {
  let payload;
  try {
    const res = await fetch(api, {headers: {"User-Agent":"Helio-Discord"},
      cf: {cacheEverything:true,cacheTtlByStatus:{"200-299":60,"400-599":0}},
      signal: AbortSignal.timeout(10000)});
    if (!res.ok) throw Error();
    const builds = options(await res.json());
    if (!builds.length) throw Error();
    payload = {content:"**Helio**  ·  Choose your Minecraft version.",
      components:row({type:3,custom_id:"helio:version",placeholder:"Minecraft version",options:builds})};
  } catch {
    payload = {content:"Couldn’t load the version list. Try /install again or browse GitHub.",
      components:row(link("Releases",releases))};
  }
  const endpoint = "https://discord.com/api/v10/webhooks/"+event.application_id+"/"+
    encodeURIComponent(event.token)+"/messages/@original";
  for (let attempt=0;attempt<2;attempt++) {
    try {
      const res = await fetch(endpoint,{method:"PATCH",redirect:"error",
        headers:{"Content-Type":"application/json"},body:JSON.stringify(payload)});
      if (res.ok || (res.status<500 && res.status!==429)) return;
    } catch {}
    await new Promise(resolve => setTimeout(resolve,1200));
  }
}

export default {
  async fetch(req, env, ctx) {
    if (req.method==="GET") return new Response("Helio is running. Use /install in Discord.");
    if (req.method!=="POST") return new Response(null,{status:405});
    const sig=req.headers.get("X-Signature-Ed25519");
    const ts=req.headers.get("X-Signature-Timestamp");
    const reject=()=>new Response("Invalid request",{status:401});
    if (!/^[a-f0-9]{128}$/i.test(sig) || !/^\d{10}$/.test(ts) ||
        Math.abs(Date.now()/1000-Number(ts))>300) return reject();
    const body=await req.text();
    const key=await crypto.subtle.importKey("raw",hex(env.DISCORD_PUBLIC_KEY),"Ed25519",false,["verify"]);
    if (!await crypto.subtle.verify("Ed25519",key,hex(sig),new TextEncoder().encode(ts+body))) return reject();
    const event=JSON.parse(body);
    if (event.application_id!==env.DISCORD_APP_ID) return reject();
    if (event.type===1) return Response.json({type:1});
    if (event.type===2 && event.data?.name==="install") {
      ctx.waitUntil(picker(event));
      return Response.json({type:5,data:{flags:64}});
    }
    if (event.type===3 && event.data?.custom_id==="helio:version") {
      const value=event.data.values?.[0];
      const match=/^(\d+\.\d+(?:\.\d+)?)\|(\d+\.\d+\.\d+)\|([a-f0-9]{64})$/.exec(value);
      if (!match || !event.message?.components?.[0]?.components?.[0]?.options?.some(o=>o.value===value))
        return message("Run /install again for current versions.");
      const [,game,version,digest]=match;
      const url=releases+"/download/v"+version+"/Helium-Textures-"+version+"-fabric-"+game+".jar";
      return Response.json({type:7,data:{
        content:"**Helium Textures "+version+" · Fabric "+game+"**\nClose Minecraft. Open the downloaded JAR with Java 21 and select your profile’s mods folder.\nDiscord application ID  "+env.DISCORD_APP_ID+"\nSHA-256  "+digest,
        components:row(link("Download for Fabric",url),link("Release notes",releases+"/tag/v"+version))}});
    }
    return message("Use /install to choose a Minecraft version.");
  }
};
