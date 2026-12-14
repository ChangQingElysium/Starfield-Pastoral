package com.stardew.craft.client.interior;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;

/** Copies view-owned visibility/order data while retaining the shared region meshes. */
final class TownDoorSodiumLists {
    private Field lists;
    private Field region;
    private Field[] arrays;
    private Field[] scalars;
    private Constructor<?> sortedConstructor;
    private Constructor<?> regionConstructor;

    /** Only reuse the previous private snapshot of this same view, never Sodium's shared empty list. */
    @SuppressWarnings("unchecked")
    Object copy(Object source, Object previous) throws ReflectiveOperationException {
        if (source == previous) return previous;
        if (lists == null) resolve(source.getClass());
        var originals = (ObjectArrayList<?>) lists.get(source);
        var copies = previous == null ? new ObjectArrayList<Object>(originals.size())
                : (ObjectArrayList<Object>) lists.get(previous);
        for (int i = 0; i < originals.size(); i++) {
            Object original = originals.get(i);
            Object owner = region.get(original);
            Object copy = i < copies.size() ? copies.get(i) : null;
            // Visibility order can change on any frame. A ChunkRenderList permanently
            // references its RenderRegion and must never be reused for another region.
            if (copy == null || region.get(copy) != owner) {
                copy = regionConstructor.newInstance(owner);
                if (i == copies.size()) copies.add(copy);
                else copies.set(i, copy);
            }
            for (Field array : arrays) {
                Object from = array.get(original);
                System.arraycopy(from, 0, array.get(copy), 0, Array.getLength(from));
            }
            for (Field scalar : scalars) {
                if (scalar.getType() == int.class) scalar.setInt(copy, scalar.getInt(original));
                else scalar.set(copy, scalar.get(original));
            }
        }
        if (copies.size() > originals.size()) copies.size(originals.size());
        return previous == null ? sortedConstructor.newInstance(copies) : previous;
    }

    private void resolve(Class<?> sorted) throws ReflectiveOperationException {
        Class<?> chunkList = Class.forName(sorted.getPackageName() + ".ChunkRenderList",
                false, sorted.getClassLoader());
        Field nextLists = field(sorted, "lists");
        region = field(chunkList, "region");
        // Newer backends keep geometry bitsets, sort state and the previous camera section
        // alongside the lists. An outer view must own all of these after the nested pass.
        var arrayFields = new ArrayList<Field>();
        var scalarFields = new ArrayList<Field>();
        for (var member : chunkList.getDeclaredFields()) {
            if (Modifier.isStatic(member.getModifiers()) || member.equals(region)) continue;
            Class<?> type = member.getType();
            if (type.isArray() && type.getComponentType().isPrimitive()) arrayFields.add(member);
            else if (type.isPrimitive() && !Modifier.isFinal(member.getModifiers())) scalarFields.add(member);
            else throw new NoSuchFieldException("Unsupported Sodium per-view state: " + member);
            member.setAccessible(true);
        }
        arrays = arrayFields.toArray(Field[]::new);
        scalars = scalarFields.toArray(Field[]::new);
        regionConstructor = chunkList.getConstructor(region.getType());
        sortedConstructor = sorted.getDeclaredConstructor(nextLists.getType());
        sortedConstructor.setAccessible(true);
        lists = nextLists;
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
