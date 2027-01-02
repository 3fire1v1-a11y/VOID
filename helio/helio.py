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
                builds[game] = (rank, url, digest[7:])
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
        rank, url, digest = self.builds[game]
        version = ".".join(map(str, rank))
        view = discord.ui.View()
        view.add_item(discord.ui.Button(label="Download for Fabric", url=url))
        view.add_item(discord.ui.Button(label="Release notes",
                      url=f"https://github.com/{REPO}/releases/tag/v{version}"))
        instructions = ("Open the downloaded JAR with Java 21 and select your profile’s mods folder."
                        if rank >= (2, 5, 0) else "Place the JAR in your profile’s mods folder.")
        await interaction.response.edit_message(
            content=f"**Helium Textures {version} · Minecraft {game}**\n"
                    f"Close Minecraft first. {instructions} Then start Fabric.\n"
                    f"Appearance → Discord → Paste app ID   `{interaction.application_id}`\n"
                    f"SHA-256 `{digest}`", view=view)


class Helio(discord.Client):
    async def setup_hook(self):
        await tree.sync()
        print(f"Public application ID for Helium: {self.application_id}")
        print(discord.utils.oauth_url(self.application_id, permissions=discord.Permissions.none(),
                                     scopes=("bot", "applications.commands")))


client = Helio(intents=discord.Intents.none())
tree = app_commands.CommandTree(client)


@tree.command(name="install", description="Choose a Minecraft version and download Helium Textures")
async def install(interaction: discord.Interaction):
    await interaction.response.defer(ephemeral=True)
    try:
        builds = await catalog()
    except (OSError, ValueError, KeyError):
        await interaction.edit_original_response(content="GitHub is unavailable. Try /install again later.")
        return
    if not builds:
        await interaction.edit_original_response(content="No compatible stable Fabric builds found.")
        return
    view = discord.ui.View(timeout=180)
    view.add_item(Versions(builds))
    await interaction.edit_original_response(
        content="**Helio**  ·  Select your Fabric version within three minutes.", view=view)


if __name__ == "__main__":
    token = os.environ.get("HELIO_BOT_TOKEN")
    if not token:
        print("Create Helio in Discord's Developer Portal. Copy the bot token only into this hidden prompt.")
        if input("Open Developer Portal? [Y/n] ").lower() != "n":
            webbrowser.open("https://discord.com/developers/applications")
        token = getpass.getpass("Helio bot token (hidden): ").strip()
    if token:
        client.run(token)

