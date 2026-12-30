# BetterPvP's Paper

A fork of [Paper](https://github.com/PaperMC/Paper) that the BetterPvP servers run. This page lists every change we made to it. Everything else is Paper's own, see [Paper's README](../README.md).

## What we changed

### Combat

| Change | Why |
|---|---|
| Arrows and other projectiles hit players the shooter can't see, unless the target is in creative or spectator mode | An invisible player can still be hit |
| Arrows leave from the side of the bow hand, as in Minecraft 1.8 | The aim of older PvP |
| The shooter's own movement no longer adds to a projectile's speed (`disable-relative-projectile-velocity` is on by default) | Arrows fly where you aim, also while running |

### Optimizations

| Change | Why |
|---|---|
| A plugin's class is looked up only where it can be, and a miss is cheaper | Faster server starts |
| The class that calls an event handler is made when the handler gets its first event | Faster server starts. A server has over a thousand handlers, and most get no event while it starts |
| Stronghold positions are worked out when something first asks for them | Faster server starts. Most of our worlds have no strongholds |
| Block states with equal shapes hold one copy of them | About 90 MB less memory for each server. Block states hold 172,000 shapes, most of them equal |

### Builds and releases

| Change | Why |
|---|---|
| A tag such as `26.3-bpvp.1` builds the jar and attaches it to a release | Our server image pins a release |
| Released jars carry their build number, time and branch | `/version` shows which build a server runs |

## Changing it

- Work goes into the branch of the Minecraft version, now `ver/26.3`.
- A change to Paper adds its line above in the same pull request, under the category that fits. Add a category when none does. Remove the line when the change goes away.
- To see the code of every change, compare with the Paper commit that was merged last: `git diff $(git merge-base upstream/main ver/26.3) ver/26.3`, with `upstream` being PaperMC's repository.
- [CONTRIBUTING.md](../CONTRIBUTING.md) explains how Paper's patches work.
