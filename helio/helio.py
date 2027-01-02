"""Helio — private Discord release picker for Helium Textures."""
import asyncio
import getpass
import json
import os
import re
import time
import urllib.request
import webbrowser
import discord
from discord import app_commands

REPO = "3fire1v1-a11y/Helium-Textures"
API = f"https://api.github.com/repos/{REPO}/releases?per_page=100"
ASSET = re.compile(r"Helium-Textures-(\d+\.\d+\.\d+)-fabric-(\d+\.\d+(?:\.\d+)?)\.jar")
cache = {}
expires = 0
lock = asyncio.Lock()


def releases(rows):
    builds = {}
    for row in rows:
        if row.get("draft") or row.get("prerelease"):
            continue
        for asset in row.get("assets", []):
            match = ASSET.fullmatch(asset["name"])
            if not match:
                continue
            version, game = match.groups()
            url = f"https://github.com/{REPO}/releases/download/v{version}/{asset['name']}"
            digest = asset.get("digest") or ""
            if (row["tag_name"] != "v" + version or asset["browser_download_url"] != url
                    or not re.fullmatch("sha256:[0-9a-f]{64}", digest)):
                continue
            rank = tuple(map(int, version.split(".")))
            if game not in builds or rank > builds[game][0]:
                builds[game] = (rank, url, asset.get("download_count"), row.get("published_at"))
    return builds


def fetch():
    req = urllib.request.Request(API, headers={"User-Agent": "Helio-release-picker"})
    with urllib.request.urlopen(req, timeout=12) as res:
        return releases(json.load(res))


async def catalog():
    global cache, expires
    async with lock:
        if time.monotonic() >= expires:
            cache = await asyncio.to_thread(fetch)
            expires = time.monotonic() + 60
        return cache


class Versions(discord.ui.Select):
    def __init__(self, builds):
        self.builds = builds
        games = sorted(builds, key=lambda g: tuple(map(int, g.split("."))), reverse=True)
        super().__init__(placeholder="Choose your Minecraft version", options=[
            discord.SelectOption(label=f"Minecraft {game}", value=game, description="Fabric")
            for game in games[:25]])

    async def callback(self, interaction):
        game = self.values[0]
        await interaction.response.edit_message(**card(self.builds, interaction.application_id, game))


def card(builds, app_id, game=None):
    selected = game or max(builds, key=lambda g: builds[g][0])
    rank, url, count, date = builds[selected]
    version = ".".join(map(str, rank))
    page = f"https://github.com/{REPO}/releases/tag/v{version}"
    embed = discord.Embed(title=f"Download Helium Textures {version}", url=page, color=0xbec5db,
                          description="Choose your Minecraft version for a private Fabric download.")
    embed.set_author(name="Ⅱ   Helium Texture’s")
    embed.add_field(name="◆  Version", value=version + ("\n" + date[:10] if date else ""))
    embed.add_field(name="⛏  Minecraft", value=selected + " · Fabric")
    embed.add_field(name="↓  JAR downloads", value=str(count) if count is not None else "Unavailable")
    embed.add_field(name="⚙  Requirements", value="Fabric Loader 0.18.0+\nJava 21+")
    embed.add_field(name="✓  Supported", value=" · ".join(list(builds)[:25]))
    embed.add_field(name="Install in 3 steps", inline=False,
                    value="**1.** Choose your version and download the JAR.\n"
                          "**2.** Close Minecraft. Open the JAR with Java 21 and select your mods folder.\n"
                          "**3.** Launch Fabric and press **F8**.")
    embed.add_field(name="Official downloads", inline=False,
                    value="Use the project’s GitHub releases. Helio never sends JARs by DM.")
    embed.set_image(url=f"https://raw.githubusercontent.com/{REPO}/main/helio/banner.gif")
    embed.set_footer(text=f"Helio · Application ID {app_id}")
    view = discord.ui.View(timeout=180)
    view.add_item(Versions(builds))
    if game or len(builds) == 1:
        view.add_item(discord.ui.Button(label="Download JAR", url=url, row=1))
    view.add_item(discord.ui.Button(label="GitHub Release", url=page, row=1))
    view.add_item(discord.ui.Button(label="Install guide", url=f"https://github.com/{REPO}#readme", row=1))
    return {"embed": embed, "view": view}


class Helio(discord.Client):
    async def setup_hook(self):
        if self.application.interactions_endpoint_url:
            print("Helio cannot receive commands. In Discord Developer Portal > General Information, "
                  "an Interactions Endpoint URL is routing commands elsewhere. "
                  "If this app is dedicated to Helio, clear that URL, save and restart.")
            await self.close()
            return
        await tree.sync()
        print(f"Public application ID for Helium: {self.application_id}")
        print(discord.utils.oauth_url(self.application_id, permissions=discord.Permissions.none(),
                                     scopes=("bot", "applications.commands")))


    async def on_ready(self):
        print(f"READY - {self.user} is listening for /install. Keep this window open.", flush=True)

    async def on_disconnect(self):
        if not self.is_closed():
            print("Connection lost. Waiting for Discord to reconnect.", flush=True)

    async def on_resumed(self):
        print("READY - reconnected to Discord.", flush=True)


client = Helio(intents=discord.Intents(guilds=True))
tree = app_commands.CommandTree(client)


@tree.command(name="install", description="Choose a Minecraft version and download Helium Textures")
async def install(interaction: discord.Interaction):
    try:
        builds = await asyncio.wait_for(catalog(), timeout=1.2)
    except (OSError, ValueError, KeyError, TimeoutError):
        builds = cache
    if not builds:
        url = f"https://github.com/{REPO}/releases/download/v2.5.0/Helium-Textures-2.5.0-fabric-1.21.11.jar"
        builds = {"1.21.11": ((2, 5, 0), url, None, None)}
    await interaction.response.send_message(ephemeral=True, **card(builds, interaction.application_id))


@tree.error
async def command_error(interaction, error):
    cause = getattr(error, "original", error)
    print(f"Command failed: {type(cause).__name__} (Discord code {getattr(cause, 'code', 'n/a')})", flush=True)
    message = "Helio couldn't finish this request. Try /install again."
    try:
        if interaction.response.is_done():
            await interaction.edit_original_response(content=message, view=None)
        else:
            await interaction.response.send_message(message, ephemeral=True)
    except discord.HTTPException:
        print("Discord did not accept the reply. Check connectivity and restart Helio.", flush=True)


def prompt_token():
    import tkinter as tk
    from tkinter import ttk

    root = tk.Tk()
    root.title("Helio  |  Connect to Discord")
    root.resizable(False, False)
    panel = ttk.Frame(root, padding=22)
    panel.grid()
    ttk.Label(panel, text="Discord bot token", font=("Segoe UI", 13, "bold")).grid(
        row=0, column=0, sticky="w")
    ttk.Button(panel, text="Developer Portal", command=lambda: webbrowser.open(
        "https://discord.com/developers/applications")).grid(row=0, column=1)
    value = tk.StringVar()
    message = tk.StringVar(value="Use Ctrl+V or Paste. The token stays hidden.")
    entry = ttk.Entry(panel, textvariable=value, show="*", width=44, exportselection=False)
    entry.grid(row=1, column=0, padx=(0, 10), pady=16)
    result = ""

    def changed(*_):
        message.set("Token entered. Press Enter to start." if value.get().strip()
                    else "Paste the token from the Bot tab.")

    def paste(event=None):
        try:
            value.set(root.clipboard_get().strip())
        except tk.TclError:
            message.set("No text available. Copy the bot token again.")
        entry.focus_set()
        return "break"

    def start(event=None):
        nonlocal result
        candidate = value.get().strip().removeprefix("Bot ").strip()
        if not candidate or candidate.isdigit() or any(c.isspace() for c in candidate):
            message.set("Use the bot token, not the public application ID.")
            return
        result = candidate
        value.set("")
        root.destroy()

    value.trace_add("write", changed)
    ttk.Button(panel, text="Paste", command=paste).grid(row=1, column=1, sticky="ew")
    ttk.Label(panel, textvariable=message).grid(row=2, column=0, sticky="w")
    ttk.Button(panel, text="Start Helio", command=start).grid(row=2, column=1, sticky="ew")
    entry.bind("<Control-v>", paste)
    entry.bind("<Control-V>", paste)
    root.bind("<Return>", start)
    root.bind("<Escape>", lambda event: root.destroy())
    root.after(100, entry.focus_force)
    root.mainloop()
    return result


if __name__ == "__main__":
    token = os.environ.get("HELIO_BOT_TOKEN", "").strip()
    if not token:
        try:
            token = prompt_token()
        except ImportError:
            print("Paste with Ctrl+V and press Enter. No characters will appear.")
            token = getpass.getpass("Helio bot token: ").strip()
    if token:
        print("Token received. Connecting to Discord...")
        try:
            client.run(token)
        except discord.LoginFailure:
            print("Discord rejected the token. Copy a fresh token from the Bot tab and restart Helio.")
