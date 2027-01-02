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

const banner="https://raw.githubusercontent.com/"+repo+"/main/helio/banner.gif";
const fallback={game:"1.21.11",version:"2.5.0",digest:"9dc7a8bfb2ed2ac01734e6c711052302581d8f78ea5cbbc38591d688be3540bc"};
let cached,expires=0;

async function catalog(){
  if(cached && Date.now()<expires) return cached;
  const controller=new AbortController();
  const timer=setTimeout(()=>controller.abort(),1200);
  try{
    const response=await fetch(api,{headers:{"User-Agent":"Helio-Discord"},
      signal:controller.signal,cf:{cacheEverything:true,cacheTtlByStatus:{"200-299":90,"400-599":0}}});
    if(!response.ok)throw Error();
    const rows=await response.json();
    const items=options(rows).map(option=>{
      const [game,version,digest]=option.value.split("|");
      const release=rows.find(r=>r.tag_name==="v"+version);
      const asset=release.assets.find(a=>a.digest==="sha256:"+digest);
      return {game,version,digest,date:release.published_at,count:asset.download_count};
    });
    if(!items.length)throw Error();
    cached=items;expires=Date.now()+90000;
    return items;
  }catch{
    return cached || [fallback];
  }finally{clearTimeout(timer);}
}

function card(items,appId,selected){
  const current=items.find(i=>i.game===selected) || items[0];
  const {game,version,date,count}=current;
  const page=releases+"/tag/v"+version;
  const jar=releases+"/download/v"+version+"/Helium-Textures-"+version+"-fabric-"+game+".jar";
  const embed={
    color:0xbec5db,author:{name:"Ⅱ   Helium Texture’s"},
    title:"Download Helium Textures "+version,url:page,
    description:"Choose your Minecraft version below. Helio shows the matching Fabric download privately.",
    fields:[
      {name:"◆  Version",value:"**"+version+"**"+(date?"\n<t:"+Math.floor(Date.parse(date)/1000)+":D>":""),inline:true},
      {name:"⛏  Minecraft",value:"**"+game+"**\nFabric",inline:true},
      {name:"↓  JAR downloads",value:count==null?"Unavailable":String(count),inline:true},
      {name:"⚙  Requirements",value:"Fabric Loader 0.18.0+\nJava 21+",inline:true},
      {name:"✓  Supported",value:items.map(i=>String.fromCharCode(96)+i.game+String.fromCharCode(96)).join("  "),inline:true},
      {name:"Install in 3 steps",value:"**1.** Choose your version and download the JAR.\n**2.** Close Minecraft. Open the JAR with Java 21 and select your profile’s mods folder.\n**3.** Launch Fabric and press **F8**."},
      {name:"Official downloads",value:"Only use the project’s GitHub releases. Helio never sends JARs by DM."}
    ],
    image:{url:banner},footer:{text:"Helio  •  Application ID "+appId}
  };
  const select={type:3,custom_id:"helio:version",placeholder:"Choose your Minecraft version",
    options:items.map(i=>({label:"Minecraft "+i.game,description:"Fabric · Helium "+i.version,
      value:i.game,default:i.game===selected}))};
  const download=link("Download JAR",jar);
  const links=[link("GitHub Release",page),link("Install guide","https://github.com/"+repo+"#readme")];
  if(selected || items.length===1)links.unshift(download);
  return {embeds:[embed],components:[...row(select),...row(...links)]};
}

function publicPanel(items,appId){
  const panel=card(items,appId);
  const embed=panel.embeds[0];
  embed.title="Download Helium Textures";
  embed.url=releases+"/latest";
  embed.fields=embed.fields.slice(3);
  embed.description="Choose your Minecraft version for a private download, or use **Download JAR** to see the latest builds.";
  const select=panel.components[0].components[0];
  select.custom_id="helio:public";
  select.options=items.map(i=>({label:"Minecraft "+i.game,value:i.game}));
  panel.components[1].components=[
    {type:2,style:3,label:"Download JAR",custom_id:"helio:download"},
    link("GitHub Release",embed.url),link("Install guide","https://github.com/"+repo+"#readme")
  ];
  return panel;
}

export default {
  async fetch(req, env, ctx) {
    if (req.method==="GET") return new Response("Helio is running. Persistent download panel v3.");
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
    const admin=event.guild_id && event.channel_id && (BigInt(event.member?.permissions || 0)&40n)!==0n;
    if (event.type===2 && event.data?.name==="install") {
      const privateCard=card(await catalog(),env.DISCORD_APP_ID);
      if(admin)privateCard.components.push(...row({type:2,style:1,label:"Post download panel here",custom_id:"helio:post:"+event.channel_id}));
      return Response.json({type:4,data:{flags:64,...privateCard}});
    }
    if(event.type===3 && event.data?.custom_id==="helio:post:"+event.channel_id){
      if(!admin)return message("Only server managers can publish the download panel.");
      return Response.json({type:4,data:{allowed_mentions:{parse:[]},...publicPanel(await catalog(),env.DISCORD_APP_ID)}});
    }
    if(event.type===3 && ["helio:public","helio:download"].includes(event.data?.custom_id)){
      const items=await catalog();
      const game=items.find(i=>i.game===event.data.values?.[0])?.game;
      return Response.json({type:4,data:{flags:64,...card(items,env.DISCORD_APP_ID,game)}});
    }
    if(event.type===3 && event.data?.custom_id==="helio:version"){
      const game=event.data.values?.[0];
      const items=await catalog();
      if(!items.some(i=>i.game===game))return message("Run /install again for current versions.");
      return Response.json({type:7,data:card(items,env.DISCORD_APP_ID,game)});
    }
    return message("Use /install to choose a Minecraft version.");
  }
};
