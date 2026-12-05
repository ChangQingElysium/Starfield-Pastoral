package com.stardew.craft.communitycenter;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.communitycenter.state.CCStoryFlags;
import com.stardew.craft.communitycenter.state.CommunityCenterSavedData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class CinemaBirdGameTests {
    @GameTest(template = "empty")
    public static void owlRollBeginsAfterNine(GameTestHelper test) {
        var random = net.minecraft.util.RandomSource.create(205);
        var expected = net.minecraft.util.RandomSource.create(205);
        test.assertTrue(!CinemaFlock.hasLateOwl(21 * 60, random), "Owl appeared at closing time");
        for (int i = 0; i < 32; i++) {
            test.assertTrue(CinemaFlock.hasLateOwl(21 * 60 + 10, random) == expected.nextBoolean(),
                    "Late showing did not draw its independent half chance");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void shareOnlyAnAdmittedFarmAndScreeningPhase(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var bird = ModEntities.CINEMA_BIRD.get().create(level);
        test.assertTrue(bird!=null && !bird.save(new CompoundTag()),"A visit-only bird would duplicate on chunk reload");
        var farms = FarmInstanceRegistry.get(level.getServer());
        var data = CommunityCenterSavedData.get(level);
        var host = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"FoyerOwner"));
        var mate = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"FoyerMember"));
        var other = new FakePlayer(level,new GameProfile(UUID.randomUUID(),"FoyerOther"));
        farms.createFarm(host.getUUID(),"Host","Birds",FarmType.STANDARD);
        try {
            test.assertTrue(farms.addMember(host.getUUID(),mate.getUUID()),"Could not add second viewer");
            var record = new CompoundTag();
            record.putInt("BuildDay",1);
            data.putAddonData(host.getUUID(),CCStoryFlags.CINEMA_RECORD,record);
            data.putAddonData(other.getUUID(),CCStoryFlags.CINEMA_RECORD,record.copy());
            for (var p : List.of(host,mate,other)) {
                p.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(CinemaAdmission.STORE.origin().offset(8,1,10)));
                test.assertTrue(CinemaFlock.audienceFor(p)==null,"Entering without a ticket showed a flock");
                CinemaAuditorium.recordEntry(p,CinemaAdmission.STORE);
            }
            var group = CinemaFlock.audienceFor(host);
            test.assertTrue(group!=null && group.equals(CinemaFlock.audienceFor(mate)),"Farm members saw separate flocks");
            test.assertTrue(!group.equals(CinemaFlock.audienceFor(other)),"Neighbour joined the host's flock");
            mate.getPersistentData().getCompound("stardewcraft:cinema_admission").putBoolean("AfterShow",true);
            var resting = CinemaFlock.audienceFor(mate);
            test.assertTrue(resting!=null && resting.roost() && !group.equals(resting),"Resting and active flocks mixed");
            mate.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(CinemaAuditorium.origin(CinemaAdmission.STORE).offset(8,1,4)));
            test.assertTrue(CinemaFlock.audienceFor(mate)==null,"Auditorium still counted as foyer");
            var joja = record.copy();
            joja.putBoolean("Joja",true);
            data.putAddonData(other.getUUID(),CCStoryFlags.CINEMA_RECORD,joja);
            other.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(CinemaAdmission.CENTER.origin().offset(8,1,10)));
            CinemaAuditorium.recordEntry(other,CinemaAdmission.CENTER);
            test.assertTrue(CinemaFlock.audienceFor(other)==null,"Joja foyer acquired birds");
            CinemaAuditorium.leave(host);
            test.assertTrue(CinemaFlock.audienceFor(host)==null,"Former viewer retained the flock");
        } finally {
            data.removeAddonData(other.getUUID(),CCStoryFlags.CINEMA_RECORD);
            farms.deleteFarm(host.getUUID());
        }
        test.succeed();
    }
}
