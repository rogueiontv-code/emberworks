package com.rogueion.emberworks.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class Preview implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            for (String c : """
                    gamemode creative @a
                    time set 13500
                    fill 0 -60 0 16 -60 12 minecraft:deepslate_tiles
                    fill 0 -59 9 16 -55 9 minecraft:stone_bricks
                    fill 1 -59 7 15 -59 7 emberworks:copper_conduit
                    setblock 15 -59 6 emberworks:firebox[facing=north]
                    setblock 0 -59 7 emberworks:firebox[facing=north]
                    setblock 12 -59 6 emberworks:crusher[facing=north]
                    setblock 9 -59 6 emberworks:press[facing=north]
                    setblock 6 -59 6 emberworks:smelter[facing=north]
                    setblock 3 -59 6 emberworks:heat_vent
                    data merge block 15 -59 6 {target:1750,Items:[{Slot:0b,id:"minecraft:coal_block",count:9}]}
                    data merge block 0 -59 7 {target:1750,Items:[{Slot:0b,id:"minecraft:coal_block",count:9}]}
                    data merge block 3 -59 6 {limit:1400}
                    data merge block 12 -59 6 {Items:[{Slot:0b,id:"minecraft:raw_gold",count:60}]}
                    data merge block 9 -59 6 {Items:[{Slot:0b,id:"minecraft:iron_ingot",count:60}]}
                    data merge block 6 -59 6 {Items:[{Slot:0b,id:"emberworks:crushed_copper",count:60}]}
                    item replace entity @a hotbar.0 with emberworks:crusher
                    item replace entity @a hotbar.1 with emberworks:smelter
                    item replace entity @a hotbar.2 with emberworks:press
                    item replace entity @a hotbar.3 with emberworks:heat_vent
                    item replace entity @a hotbar.4 with emberworks:copper_lining
                    item replace entity @a hotbar.5 with emberworks:cracked_gold_lining
                    item replace entity @a hotbar.6 with emberworks:crushed_iron
                    item replace entity @a hotbar.7 with emberworks:gold_plate
                    item replace entity @a hotbar.8 with emberworks:diamond_lining
                    tp @a 8 -58.2 1.4 0 14
                    """.split("\n")) if (!c.isBlank()) world.getServer().runCommand(c.trim());
            context.waitTicks(560);
            context.takeScreenshot("one");
            world.getServer().runCommand("tp @a 10.6 -58.4 3.6 0 24");
            context.waitTicks(34);
            context.takeScreenshot("two");
            world.getServer().runCommand("tp @a 6.6 -58.2 3.8 5 26");
            context.waitTicks(27);
            context.takeScreenshot("three");
            world.getServer().runCommand("data merge block 12 -59 6 {lining:{type:\"copper\",condition:0.0d}}");
            world.getServer().runCommand("setblock 13 -59 6 minecraft:chest[facing=north]");
            world.getServer().runCommand("tp @a 11.2 -58.1 3.6 -22 24");
            context.waitTicks(24);
            context.takeScreenshot("four");
        }
    }
}
