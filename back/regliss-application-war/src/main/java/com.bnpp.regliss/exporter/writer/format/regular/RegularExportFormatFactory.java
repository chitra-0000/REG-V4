package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.entity.GeneratedFileFormat;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.ExternalUrlFormatter;
import com.bnpp.regliss.monitoring.PerformanceMonitor;
import com.bnpp.regliss.profile.ReglissBatchProfile;
import com.bnpp.regliss.repository.AddModSupRepository;
import com.bnpp.regliss.repository.RecordRepository;
import com.bnpp.regliss.vo.AddModSupCountLine;
import com.bnpp.regliss.vo.VersionNrStartDateVO;
import com.google.common.collect.Iterables;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.NotImplementedException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.bnpp.regliss.entity.referential.FileExportFormat.*;

@Service
@ReglissBatchProfile
@Slf4j
public class RegularExportFormatFactory {
	@Autowired
	private RecordRepository recordRepo;
	@Autowired
	private AddModSupRepository addModSupRepo;
	@Autowired
	private ExternalUrlFormatter urlFormatter;

	@Value("${automatic.import.isin_code_replace_name.ids}")
	private String[] importOfIsinCodeReplaceName;

	@Value("${fircoExport.crypto.idNotes}")
	private String cryptoIdNotes;

	@Value("${fircoExport.crypto.regex}")
	private String cryptoRegex;

	//improvement idea: move all the additional export parameters in RegularFileExportData children
	public List<RegularExportFormatWriter> createAllFormats(List<GeneratedFileWriter> fileWriters, RegularFileExportData regularExportParameters) {
		Set<Long> allRecordIds = regularExportParameters.getRecordsIds();
		Set<Long> allVersionIds = regularExportParameters.getVersionIds();

		Map<Long, Optional<String>> officialDatesForRecords = null;
		Map<Long, AddModSupCountLine> aliasStatForVersions = new HashMap<>();
		if (fileWriters.stream().anyMatch(this::requiresOfficialDates)) {
			officialDatesForRecords = getOfficialDatesForRecords(allRecordIds);
		}
		if (fileWriters.stream().anyMatch(this::requiresVersionStatistics)) {
			aliasStatForVersions = getAliasStatForVersions(allVersionIds);
		}

		Map<Long, Set<VersionNrStartDateVO>> versionChangeHistory = null;
		if (fileWriters.stream().anyMatch(this::requiresVersionChangeHistory)) {
			versionChangeHistory = recordRepo.getVersionsInWhichTheRecordWasModified(allRecordIds);
		}

		List<RegularExportFormatWriter> list = new ArrayList<>();
		for (GeneratedFileWriter writer : fileWriters) {
			GeneratedFileFormat fileFormat = writer.getFileFormat();
			log.debug("Creating file generator for format: {}", fileFormat);
			switch (fileFormat.getFileFormat()) {
				case GENERIC:
					list.add(new GenericExportFormatWriter(writer, urlFormatter, aliasStatForVersions));
					break;
				case REGLISS:
					//WHAT
					list.add(new ReglissExportFormatWriter(writer, urlFormatter, officialDatesForRecords, importOfIsinCodeReplaceName));
					break;
				case VIGILANCE:
					list.add(new VigilanceExportFormatWriter(writer,  officialDatesForRecords,importOfIsinCodeReplaceName));
					break;
				case SAFEWATCH:
					list.add(new SafewatchExportFormatWriter(writer, urlFormatter, officialDatesForRecords, importOfIsinCodeReplaceName));
					break;
				case FIRCOSOFT:
					Set<String> idNotes = Collections.unmodifiableSet(
							Stream.of(cryptoIdNotes.split(","))
									.map(String::trim)
									.collect(Collectors.toSet()));
					list.add(new FircosoftExportFormatWriter(writer, urlFormatter, versionChangeHistory,idNotes,cryptoRegex));
					break;
				default:
					throw new NotImplementedException("Not a data file: " + fileFormat.getFileFormat().name());
			}
		}
		return list;
	}


	private boolean requiresVersionStatistics(GeneratedFileWriter generatedFileWriter) {
		return generatedFileWriter.getFileFormat().getFileFormat() == GENERIC;
	}


	private Map<Long, AddModSupCountLine> getAliasStatForVersions(Set<Long> allVersionIds) {
		return  allVersionIds.stream().collect(Collectors.toMap(Function.identity(),addModSupRepo::getAddModSupAliasCounts) );

	}


	private boolean requiresOfficialDates(GeneratedFileWriter fileWriter) {
		return EnumSet.of(REGLISS, VIGILANCE, SAFEWATCH).contains(fileWriter.getFileFormat().getFileFormat());
	}


	private boolean requiresVersionChangeHistory(GeneratedFileWriter fileWriter) {
		return fileWriter.getFileFormat().getFileFormat() == FIRCOSOFT;
	}


	Map<Long, Optional<String>> getOfficialDatesForRecords(Collection<Long> recordIds) {
		log.info("Fetching official dates for {} records...", recordIds.size());

		Map<Long, Optional<String>> officialDates = new HashMap<>();
		for (List<Long> ids : Iterables.partition(recordIds, 1000)) {
			PerformanceMonitor.before(PerformanceMonitor.Action.EXPORT_LOAD_OFFICIAL_DATES_FOR_RECORD);
			for (Object[] arr : recordRepo.getFirstPublishedRecordForOfficialDateByRecordIds(ids)) {
				officialDates.put((Long) arr[0], Optional.of(arr[1] == null ? "" : arr[1].toString()));
			}
			PerformanceMonitor.after(PerformanceMonitor.Action.EXPORT_LOAD_OFFICIAL_DATES_FOR_RECORD);
		}
		log.debug("Done fetching official dates: {} items", officialDates.size());
		return officialDates;
	}

}
