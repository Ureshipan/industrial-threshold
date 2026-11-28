execute in industrial_threshold:level_1 run tp @s 4.5 82 6.5 180 20
execute if entity @a[tag=it_m6_demo] in industrial_threshold:level_1 run tp @s 8.5 82 6.5 180 20
gamemode survival @s
execute at @s run spawnpoint @s ~ ~ ~
give @s industrial_threshold:field_scanner
give @s minecraft:compass
give @s minecraft:amethyst_shard 4
give @s industrial_threshold:anchor_i
give @s industrial_threshold:debug_source
give @s minecraft:cooked_beef 12
tag @s add it_m6_demo
tellraw @s [{"translate":"block.industrial_threshold.survey_drill","color":"gold"},{"text":"  →  Origin   |   "},{"translate":"key.use"}]
tellraw @s {"translate":"origin.it.start","with":["~20"],"color":"gold"}
