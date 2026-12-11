simple server utils (lts)

This is the LTS (Long term support) version of simple server utils for minecraft 26.1 and 26.2.
This version will not receive any new features, only bugfixes.

current features:
- /modlist (/ml) command - lists mods on the server
- 3 gamerules - "ssu:timesync_enabled"*, "ssu:timesync_offset"** and "ssu:text_decoration"***
- text formatting - using &<colorcode> you can format text in color
- more to come



*timesync_enabled - if true, the server time will be synced to real UTC time
**timesync_offset - time offset - set this to your timezone of choice in hours (e.g. +2 for CEST, -5 for EST and so on)
***text_decoration - if true, players with permission "ssu.misc.text_formatting" or at least moderator permission will be able to use &<colorcode> to style their messages

Note: timesync_offset does NOT adjust for daylight savings time!



For developers:

Packets:

SSUPayload type: boolean
TpsPayload type: double
HistoricalTpsPayload type and layout: List<Float> [now, five_sec, fifteen_sec, thirty_sec, one_min, five_min]