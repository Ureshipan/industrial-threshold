execute in industrial_threshold:level_1 if loaded 4 82 4 run function it_demo:platform
execute unless data storage it_demo:setup ready run schedule function it_demo:prepare 1s replace
execute if data storage it_demo:setup ready in industrial_threshold:level_1 run forceload remove 4 4
