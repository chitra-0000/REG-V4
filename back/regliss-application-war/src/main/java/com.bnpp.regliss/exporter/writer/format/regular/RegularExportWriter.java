package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.batch.service.ExportJobParameters;
import com.bnpp.regliss.batch.service.ExportPageType;
import com.bnpp.regliss.exporter.writer.ExportPagedWriter;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.profile.ReglissBatchProfile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@ReglissBatchProfile
public class RegularExportWriter extends ExportPagedWriter {

	@Autowired
	private RegularExportFormatFactory formatFactory;

	public void generateAllRegularFilesForExportMode(RegularFileExportData regularFileExportData,
													  List<GeneratedFileWriter> fileWriters,
													  ExportJobParameters exportJobParameters) {
		List<RegularExportFormatWriter> regularFormats = formatFactory.createAllFormats(fileWriters, regularFileExportData);
		for (RegularExportFormatWriter format : regularFormats) {
			format.writeHeader();
		}
		writeInPagesInAllFiles(ExportPageType.RECORDS_FULLY_LOADED_PAGE, regularFileExportData, regularFormats, exportJobParameters);
	}

}
