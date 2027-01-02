import assert from "node:assert/strict";
import worker from "../helio/worker.mjs";
const keys = await crypto.subtle.generateKey("Ed25519",true,["sign","verify"]);
const env={DISCORD_PUBLIC_KEY:Buffer.from(await crypto.subtle.exportKey("raw",keys.publicKey)).toString("hex"),DISCORD_APP_ID:"123"};
let task,reply;
const ctx={waitUntil(job){task=job;}};
async function request(data,invalid=false){
  const ts=String(Math.floor(Date.now()/1000));
  const body=JSON.stringify({...data,application_id:"123",token:"test"});
  const sig=await crypto.subtle.sign("Ed25519",keys.privateKey,Buffer.from(ts+body));
  return worker.fetch(new Request("https://example.test",{method:"POST",body:invalid?body+" ":body,
    headers:{"X-Signature-Ed25519":Buffer.from(sig).toString("hex"),"X-Signature-Timestamp":ts}}),env,ctx);
}
assert.equal((await request({type:1},true)).status,401);
assert.equal((await (await request({type:1})).json()).type,1);
const url="https://github.com/3fire1v1-a11y/Helium-Textures/releases/download/v2.5.0/Helium-Textures-2.5.0-fabric-1.21.11.jar";
globalThis.fetch=async (target,init)=>{
  if(init.method==="PATCH"){reply=JSON.parse(init.body);return Response.json({});}
  return Response.json([{tag_name:"v2.5.0",assets:[{name:url.split("/").pop(),digest:"sha256:"+"a".repeat(64),browser_download_url:url}]}]);
};
const command={type:2,data:{name:"install"}};
const result=await (await request(command)).json();
assert.equal(result.type,4);
assert.equal(result.data.flags,64);
assert.equal(task,undefined);
assert.equal(result.data.components[1].components[0].url,url);
assert.ok(result.data.embeds[0].image.url.endsWith("banner.gif"));
const menu=result.data.components[0].components[0];
const chosen=await request({type:3,data:{custom_id:menu.custom_id,values:[menu.options[0].value]}});
assert.equal((await chosen.json()).data.components[1].components[0].url,url);
const now=Date.now;
Date.now=()=>now()+120000;
globalThis.fetch=async()=>{throw Error("offline")};
assert.equal((await (await request(command)).json()).type,4);
console.log("Passed signature, PING, immediate card, selection, offline response");
assert.equal(result.data.components.length,2);
const admin={guild_id:"42",channel_id:"12",member:{permissions:"8"}};
const setup=await (await request({...command,...admin})).json();
assert.equal(setup.data.flags,64);
const publish={type:3,...admin,data:{custom_id:setup.data.components[2].components[0].custom_id}};
for(const denied of [{member:{permissions:"0"}},{channel_id:"13"}]){
  assert.equal((await (await request({...publish,...denied})).json()).data.flags,64);
}
const panel=await (await request(publish)).json();
assert.equal(panel.type,4);
assert.equal(panel.data.flags,undefined);
for(const row of panel.data.components){
  const button=row.components[0];
  const response=await (await request({type:3,data:{custom_id:button.custom_id,values:button.options?.map(o=>o.value)}})).json();
  assert.equal(response.type,4);
  assert.equal(response.data.flags,64);
  assert.equal(response.data.components[1].components[0].url,url);
}
console.log("Passed permissions, channel binding, public panel and private downloads");
