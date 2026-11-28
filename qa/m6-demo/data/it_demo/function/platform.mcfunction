fill 1 81 1 14 81 13 minecraft:polished_deepslate
fill 1 82 1 14 86 1 minecraft:polished_tuff
fill 1 82 13 14 86 13 minecraft:polished_tuff
fill 1 82 2 1 86 12 minecraft:tinted_glass
fill 14 82 2 14 86 12 minecraft:tinted_glass
fill 1 87 1 14 87 13 minecraft:smooth_stone
fill 2 86 3 13 86 3 minecraft:sea_lantern
fill 2 86 11 13 86 11 minecraft:sea_lantern
setblock 4 82 4 industrial_threshold:survey_drill
setblock 8 82 4 industrial_threshold:survey_drill
setblock 3 82 4 industrial_threshold:debug_source
setblock 9 82 4 industrial_threshold:debug_source
data merge block 3 82 4 {Limit:1000000}
data merge block 9 82 4 {Limit:1000000}
data merge block 4 82 4 {Energy:600000000,Selection:4}
data merge block 8 82 4 {Energy:600000000,Selection:4}
execute if block 4 81 6 minecraft:polished_deepslate if block 8 82 4 industrial_threshold:survey_drill run data modify storage it_demo:setup ready set value 1b
