# System design

| System | Current implementation | Authority / persistence |
|---|---|---|
| Player economy | Wallet, bank, debt fields; validated deposit/withdraw/pay | Server / overworld SavedData |
| Careers | Stable IDs, salary, reputation gate | Server / player profile |
| Work shifts | Salary payout, cooldown, energy and reputation change | Server / player profile |
| Citizens | Villager identity, profession, needs, mood, relationship | Server / citizen profile |
| Business catalogue | Static business metadata only | Code catalogue |
| Multiplayer | Uses logical-server events and server commands | Server authoritative |
| Client UI | Not implemented | Planned |
| Vehicles / city generation | Not implemented | Planned |

## Data safety
Money uses non-negative `long` values. Transfer operations reject insufficient funds and arithmetic overflow. The save loader clamps bounded stats and supplies defaults for fields absent in older saves. Work rewards cannot be claimed every tick; each profile stores the last successful work tick.
