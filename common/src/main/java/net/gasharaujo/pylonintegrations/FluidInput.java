package net.gasharaujo.pylonintegrations;

import net.gasharaujo.superpylons.block.PylonBlockEntityBase;
import net.minecraft.world.level.material.Fluid;

record FluidInput(PylonBlockEntityBase pylon, Object stack, Fluid fluid, int amount) {}
