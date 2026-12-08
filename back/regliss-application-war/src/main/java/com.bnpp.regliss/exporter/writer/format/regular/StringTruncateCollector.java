package com.bnpp.regliss.exporter.writer.format.regular;

import java.util.Collections;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;

/**
 * Collector for joining strings .Truncates result to maximumLength but keeps whole words in result.
 */
public class StringTruncateCollector implements Collector<CharSequence, StringTruncate, String> {
    private Supplier<StringTruncate> supplier;

    /**
     * add parts to string until maximulLength is reached.
     * @param delimiter
     * @param maximumLength
     * @return
     */
    public static StringTruncateCollector toTruncatedString(final CharSequence delimiter, int maximumLength) {
        return new StringTruncateCollector(delimiter,maximumLength);
    }

    public static StringTruncateCollector toTruncatedStringAccu(StringTruncate stringTruncate) {
        return new StringTruncateCollector(stringTruncate);

    }

    public StringTruncateCollector(final CharSequence delimiter, int maximumLength) {
        this.supplier = () -> new StringTruncate(delimiter, maximumLength);
    }

    public StringTruncateCollector(StringTruncate stringTruncate) { this.supplier = () -> stringTruncate; }
    @Override
    public Supplier<StringTruncate> supplier() { return supplier; }

    @Override
    public BiConsumer<StringTruncate, CharSequence> accumulator() { return StringTruncate::add; }

    @Override
    public BinaryOperator<StringTruncate> combiner() { return StringTruncate::merge; }

    @Override
    public Function<StringTruncate, String> finisher() { return StringTruncate::toString; }

    @Override
    public Set<Characteristics> characteristics() { return Collections.emptySet(); }

}
