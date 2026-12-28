package dev.wyverncraft.beast;

import dev.wyverncraft.api.AddonApi;

import java.util.function.BooleanSupplier;

/**
 * A state that the baton puts a beast in at once.
 *
 * @param name of the text {@code beast_condition.<namespace>.<name>}
 * @param now  whether it is in it, on both sides
 * @param put  server side
 */
@AddonApi
public record BeastCondition(String name, BooleanSupplier now, Runnable put) {}
