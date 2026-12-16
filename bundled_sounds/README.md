# Your sound effects

Put your own sound files here, named after the slot they replace. They're packed into the mod when it's built.
`.ogg` is used as-is; `.wav` and `.mp3` are converted (mono, Ogg Vorbis) during the build. A slot with no file
keeps its default vanilla sound.

| File name | Plays when |
| --- | --- |
| `spin_dash_charge` | revving a spin dash (each rev) |
| `spin_dash_release` | releasing a spin dash |
| `ring_loss` | getting hit and scattering your rings |
| `ring` | picking scattered rings back up |
| `badnik_destroy` | destroying a badnik |
| `spring` | bouncing off a spring |
| `dash_panel` | hitting a dash panel |
| `monitor_break` | breaking an item monitor |
| `transform` | going Super (or any form) |
| `revert` | reverting from Super |
| `skid` | skidding (plays every few ticks while you skid, so keep it short) |

Example: `bundled_sounds/spring.wav`. Your sounds play at normal pitch; the vanilla defaults keep the pitch tweaks
they had.
