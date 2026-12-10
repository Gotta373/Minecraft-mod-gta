package com.maniaccity.api;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Tiny ordered registry used by all extension libraries. */
public final class SimpleRegistry<T extends Identified> {
    private final String name;
    private final Map<ResourceLocation, T> entries = new LinkedHashMap<>();

    public SimpleRegistry(String name) {
        this.name = name;
    }

    public <V extends T> V register(V value) {
        if (entries.putIfAbsent(value.id(), value) != null) {
            throw new IllegalStateException("Duplicate " + name + ": " + value.id());
        }
        return value;
    }

    public T get(ResourceLocation id) {
        return entries.get(id);
    }

    public T getOrDefault(ResourceLocation id, T fallback) {
        return entries.getOrDefault(id, fallback);
    }

    public Collection<T> all() {
        return Collections.unmodifiableCollection(entries.values());
    }
}
