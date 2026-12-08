package com.bnpp.regliss.exporter.writer.format.regular;

import org.apache.commons.lang.StringUtils;

/**
 * Wrapper over StringBuilder that will not add content over maxLength limit
 *
 */
public class LimitedStringBuilder {
    private StringBuilder builder = new StringBuilder();
    private int maxLength;

    public LimitedStringBuilder(int maxLength) { this.maxLength = maxLength; }

    public StringBuilder append(String str) {
        if (StringUtils.isEmpty(str))
            return builder;
        if (maxLength > builder.length() + str.length()) {
            builder.append(str);
        }
        return builder;
    }

    public void removeLastChar() { builder.setLength(builder.length() - 1); }

    public int length() { return builder.length(); }

    public String toString() { return builder.toString(); }
}
