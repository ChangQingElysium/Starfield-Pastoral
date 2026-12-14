package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.IdMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.chunk.MissingPaletteEntryException;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.concurrent.locks.ReentrantLock;

/**
 * Serializes palette growth and bit-storage writes; slot reads are lock-free and only fall back
 * to the lock when they observe a palette that is still growing.
 * Keeps the vanilla checked-writer detector; callback traversal methods are not locked.
 * Vanilla acquire/release can span an asynchronous world-generation handoff, so the
 * thread-owned lock covers individual operations, never that detector's lifetime.
 */
@Mixin(PalettedContainer.class)
public abstract class PalettedContainerStateAccessMixin<T> {
    @Unique
    private final ReentrantLock stardewcraft$stateAccessLock = new ReentrantLock();

    // Checked writes must take this lock before the vanilla detector, just like read/write/pack.
    @WrapMethod(method = "getAndSet(IIILjava/lang/Object;)Ljava/lang/Object;")
    private T stardewcraft$getAndSetCheckedState(int x, int y, int z, T state, Operation<T> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call(x, y, z, state);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "set(IIILjava/lang/Object;)V")
    private void stardewcraft$setCheckedState(int x, int y, int z, T state, Operation<Void> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            original.call(x, y, z, state);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "pack(Lnet/minecraft/core/IdMap;Lnet/minecraft/world/level/chunk/PalettedContainer$Strategy;)Lnet/minecraft/world/level/chunk/PalettedContainerRO$PackedData;")
    private PalettedContainerRO.PackedData<T> stardewcraft$packState(IdMap<T> registry,
            PalettedContainer.Strategy strategy, Operation<PalettedContainerRO.PackedData<T>> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call(registry, strategy);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "getSerializedSize()I")
    private int stardewcraft$serializedStateSize(Operation<Integer> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call();
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "read(Lnet/minecraft/network/FriendlyByteBuf;)V")
    private void stardewcraft$readState(FriendlyByteBuf buffer, Operation<Void> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            original.call(buffer);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "write(Lnet/minecraft/network/FriendlyByteBuf;)V")
    private void stardewcraft$writeState(FriendlyByteBuf buffer, Operation<Void> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            original.call(buffer);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    // Slot reads are the hottest call in the game (collision, lighting, spawning, chunk meshing).
    // Vanilla publishes palette + storage together through the volatile data field, so a read
    // either sees a consistent snapshot or races in-place palette growth. That race surfaces as
    // a missing/unpublished palette entry; only then retry under the writers' lock.
    @WrapMethod(method = "get(I)Ljava/lang/Object;")
    private T stardewcraft$getState(int index, Operation<T> original) {
        try {
            T value = original.call(index);
            if (value != null) return value;
        } catch (MissingPaletteEntryException | ArrayIndexOutOfBoundsException | NullPointerException ignored) {
            // Fall through to the serialized read below.
        }
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call(index);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "getAndSet(ILjava/lang/Object;)Ljava/lang/Object;")
    private T stardewcraft$getAndSetState(int index, T state, Operation<T> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call(index, state);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "set(ILjava/lang/Object;)V")
    private void stardewcraft$setState(int index, T state, Operation<Void> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            original.call(index, state);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "onResize(ILjava/lang/Object;)I")
    private int stardewcraft$resizeState(int bits, T state, Operation<Integer> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call(bits, state);
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }

    @WrapMethod(method = "copy()Lnet/minecraft/world/level/chunk/PalettedContainer;")
    private PalettedContainer<T> stardewcraft$copyState(Operation<PalettedContainer<T>> original) {
        stardewcraft$stateAccessLock.lock();
        try {
            return original.call();
        } finally {
            stardewcraft$stateAccessLock.unlock();
        }
    }
}
