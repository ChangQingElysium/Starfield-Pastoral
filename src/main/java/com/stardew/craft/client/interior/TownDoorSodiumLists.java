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

    Object copy(Object source) throws ReflectiveOperationException {
        if (lists == null) resolve(source.getClass());
        var originals = (ObjectArrayList<?>) lists.get(source);
        var copies = new ObjectArrayList<Object>(originals.size());
        for (Object original : originals) {
            Object copy = regionConstructor.newInstance(region.get(original));
            for (Field array : arrays) {
                Object from = array.get(original);
                Object to = array.get(copy);
                System.arraycopy(from, 0, to, 0, Array.getLength(from));
            }
            for (Field scalar : scalars) scalar.set(copy, scalar.get(original));
            copies.add(copy);
        }
        return sortedConstructor.newInstance(copies);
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
