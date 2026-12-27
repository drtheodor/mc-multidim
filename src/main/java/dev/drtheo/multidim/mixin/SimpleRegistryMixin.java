package dev.drtheo.multidim.mixin;

import com.google.common.collect.Iterators;
import com.mojang.serialization.Lifecycle;
import dev.drtheo.multidim.api.MutableRegistry;
import it.unimi.dsi.fastutil.objects.ObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.SimpleRegistry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

@Mixin(SimpleRegistry.class)
public abstract class SimpleRegistryMixin<T> implements MutableRegistry<T> {

    @Shadow @Final private Map<Identifier, RegistryEntry.Reference<T>> idToEntry;
    @Shadow @Final private Map<T, RegistryEntry.Reference<T>> valueToEntry;
    @Shadow @Final private Reference2IntMap<T> entryToRawId;
    @Shadow @Final private ObjectList<RegistryEntry.Reference<T>> rawIdToEntry;
    @Shadow @Final private Map<RegistryKey<T>, RegistryEntry.Reference<T>> keyToEntry;
    @Shadow @Final private Map<RegistryKey<T>, RegistryEntryInfo> keyToEntryInfo;

    @Shadow private boolean frozen;

    @Shadow public abstract RegistryEntry.Reference<T> add(RegistryKey<T> key, T value, RegistryEntryInfo info);

    @Shadow public abstract boolean contains(RegistryKey<T> key);

    @Inject(method = "iterator", at = @At("HEAD"), cancellable = true)
    private void multidim$iterator(CallbackInfoReturnable<Iterator<T>> cir) {
        cir.setReturnValue(Iterators.transform(
                Iterators.filter(this.rawIdToEntry.iterator(), Objects::nonNull),
                RegistryEntry.Reference::value));
    }

    @Inject(method = "streamEntries", at = @At("RETURN"), cancellable = true)
    private void multidim$streamEntries(CallbackInfoReturnable<Stream<RegistryEntry.Reference<T>>> cir) {
        cir.setReturnValue(cir.getReturnValue().filter(Objects::nonNull));
    }

    @Override
    public boolean multidim$remove(T entry) {
        RegistryEntry.Reference<T> registryEntry = this.valueToEntry.get(entry);

        if (registryEntry == null)
            return false;

        int rawId = this.entryToRawId.removeInt(entry);

        if (rawId == -1)
            return false;

        this.rawIdToEntry.set(rawId, null);
        this.idToEntry.remove(registryEntry.registryKey().getValue());
        this.keyToEntry.remove(registryEntry.registryKey());
        this.keyToEntryInfo.remove(registryEntry.registryKey());
        this.valueToEntry.remove(entry);

        return true;
    }

    @Override
    public boolean multidim$remove(Identifier key) {
        RegistryEntry.Reference<T> entry = this.idToEntry.get(key);
        return entry != null && entry.hasKeyAndValue() && this.multidim$remove(entry.value());
    }

    @Override
    public void multidim$freeze() {
        this.frozen = true;
    }

    @Override
    public void multidim$unfreeze() {
        this.frozen = false;
    }

    @Override
    public boolean multidim$isFrozen() {
        return this.frozen;
    }

    @Override
    public boolean multidim$contains(RegistryKey<T> key) {
        return this.contains(key);
    }

    @Override
    public RegistryEntry.Reference<T> multidim$add(RegistryKey<T> key, T entry, Lifecycle lifecycle) {
        return this.add(key, entry, new RegistryEntryInfo(Optional.empty(), lifecycle));
    }
}