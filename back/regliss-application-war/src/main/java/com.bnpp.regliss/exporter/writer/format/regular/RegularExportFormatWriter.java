package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.ExportFormatWriter;

public abstract class RegularExportFormatWriter extends ExportFormatWriter {
	protected RegularExportFormatWriter(GeneratedFileWriter fileWriter) { super(fileWriter); }

	abstract void writeHeader();
}
