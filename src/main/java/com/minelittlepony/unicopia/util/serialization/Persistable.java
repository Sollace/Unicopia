package com.minelittlepony.unicopia.util.serialization;

import java.util.function.Consumer;
import java.util.function.Function;

import com.minelittlepony.unicopia.Unicopia;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.storage.NbtReadView;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.ErrorReporter;

public interface Persistable {
    void read(ReadView input);

    void write(WriteView output);

    @Deprecated
    static NbtCompound writeToNbt(Entity context, Consumer<WriteView> writeAction) {
        try (ErrorReporter.Logging logging = new ErrorReporter.Logging(context.getErrorReporterContext(), Unicopia.LOGGER)) {
            var writeView = NbtWriteView.create(logging, context.getRegistryManager());
            writeAction.accept(writeView);
            return writeView.getNbt();
        }
    }

    @Deprecated
    static <T> T readFromNbt(Entity context, NbtCompound nbt, Function<ReadView, T> readAction) {
        try (ErrorReporter.Logging logging = new ErrorReporter.Logging(context.getErrorReporterContext(), Unicopia.LOGGER)) {
            var view = NbtReadView.create(logging, context.getRegistryManager(), nbt);
            return readAction.apply(view);
        }
    }

    @Deprecated
    static void readFromNbt(Entity context, NbtCompound nbt, Consumer<ReadView> readAction) {
        try (ErrorReporter.Logging logging = new ErrorReporter.Logging(context.getErrorReporterContext(), Unicopia.LOGGER)) {
            var view = NbtReadView.create(logging, context.getRegistryManager(), nbt);
            readAction.accept(view);
        }
    }
}
