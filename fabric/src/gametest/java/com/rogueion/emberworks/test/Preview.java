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
                    fill 0 -60 0 14 -60 12 minecraft:deepslate_tiles
                    fill 0 -59 9 14 -55 9 minecraft:stone_bricks
                    setblock 2 -59 6 emberworks:firebox[facing=north]
                    setblock 3 -59 6 emberworks:copper_conduit
                    setblock 4 -59 6 emberworks:copper_conduit
                    setblock 5 -59 6 emberworks:copper_conduit
                    setblock 5 -58 6 emberworks:copper_conduit
                    setblock 5 -57 6 emberworks:copper_conduit
                    setblock 6 -57 6 emberworks:copper_conduit
                    setblock 9 -59 6 emberworks:firebox[facing=north]
                    setblock 10 -59 6 emberworks:copper_conduit
                    setblock 11 -59 6 emberworks:copper_conduit
                    setblock 11 -58 6 emberworks:copper_conduit
                    setblock 13 -59 6 emberworks:firebox[facing=west]
                    data merge block 2 -59 6 {target:1750,Items:[{Slot:0b,id:"minecraft:coal_block",count:9}]}
                    data merge block 9 -59 6 {target:1000,Items:[{Slot:0b,id:"minecraft:coal",count:9}]}
                    item replace entity @a weapon.mainhand with emberworks:hand_drill[emberworks:heat_charge=2500]
                    item replace entity @a hotbar.1 with emberworks:hand_drill
                    item replace entity @a hotbar.2 with emberworks:firebox
                    item replace entity @a hotbar.3 with emberworks:copper_conduit 16
                    item replace entity @a hotbar.4 with emberworks:thermometer
                    tp @a 6.5 -59 1.6 5 12
                    """.split("\n")) if (!c.isBlank()) world.getServer().runCommand(c.trim());
            context.waitTicks(460);
            context.takeScreenshot("one");
            world.getServer().runCommand("tp @a 4.6 -59 3.6 12 14");
            context.waitTicks(20);
            context.takeScreenshot("two");
            world.getServer().runCommand("summon minecraft:armor_stand 11.5 -59 4.5 {ShowArms:1b,NoBasePlate:1b,Rotation:[140f,0f],equipment:{mainhand:{id:\"emberworks:hand_drill\",count:1,components:{\"emberworks:heat_charge\":4000}}}}");
            world.getServer().runCommand("item replace entity @a weapon.mainhand with emberworks:thermometer");
            world.getServer().runCommand("tp @a 10.2 -59 2.4 -22 14");
            context.waitTicks(20);
            context.takeScreenshot("three");
            world.getServer().runCommand("item replace entity @a weapon.mainhand with emberworks:hand_drill[emberworks:heat_charge=2500]");
            world.getServer().runCommand("tp @a 6.5 -59 -3.5 180 20");
            context.getInput().pressKey(options -> options.keyTogglePerspective);
            context.getInput().pressKey(options -> options.keyTogglePerspective);
            context.waitTicks(40);
            context.takeScreenshot("four");
        }
    }
}
