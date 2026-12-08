package com.bnpp.regliss.exporter.writer.format.regular;

import java.util.Objects;
import java.util.StringJoiner;

/**
 * truncate join strings keeping whole words
 * Will be used as accumulator in a collector
 */
public final class StringTruncate {
	private StringJoiner joiner;
	private int maximumLength;
	private boolean firstAdded = false;
	private int delimiterLength;
	public StringTruncate(final CharSequence delimiter, int maximumLength) {
		this.joiner = new StringJoiner(delimiter);
		this.maximumLength = maximumLength;
		this.delimiterLength=delimiter.length();
	}


	public StringTruncate add(CharSequence newElement) {
		if (acceptInput(newElement)) {
			joiner.add(newElement);
		}
		firstAdded = true;
		return this;
	}


	public StringTruncate merge(final StringTruncate other) {
		if (acceptInput(Objects.requireNonNull(other).length())) {
			joiner.merge(other.joiner);
		}
		firstAdded = true;
		return this;
	}


	private boolean acceptInput(int incomingLength) {
		return length() + incomingLength+delimiterLength  <= maximumLength || !firstAdded;
	}


	private boolean acceptInput(CharSequence newElement) {
		if(newElement==null){
			return false;
		}
		return acceptInput(newElement.length());
	}


	public int length() { return joiner.length(); }

	@Override
	public String toString() { return joiner.toString(); }
}
