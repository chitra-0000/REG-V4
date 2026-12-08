package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.batch.service.ExportPageType;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportExtension;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.record.RecordType;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.FileExportData;
import com.bnpp.regliss.utils.NullObjectUtils;
import com.bnpp.regliss.vo.export.ExportElementData;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;

import java.util.*;
import java.util.stream.Stream;

import static com.bnpp.regliss.exporter.writer.format.regular.ExportFormatters.getLastNameOrIsinCondition;
import static java.util.Comparator.nullsLast;
import static java.util.stream.Collectors.joining;

@Slf4j
public class VigilanceExportFormatWriter extends RegularExportFormatWriter {
	public static final String HEADER="Type;N°;;FULL NAME;OTHER NAME;DOB;POB;FURTHER DETAILS;ADDRESS;CITIZENSHIP;Individual/Body/entities;AUTHORITY;DATE";
	private static final int MAX_FIELD_LENGTH = 4000;
	private static final int MAX_DOB_LENGTH = 255;
	private static final EnumMap<RecordType, String> RECORD_TYPE_VALUES = new EnumMap<>(RecordType.class);
	static {
		RECORD_TYPE_VALUES.put(RecordType.PERSON, "Individual");
		RECORD_TYPE_VALUES.put(RecordType.ENTITY, "Entity");
		RECORD_TYPE_VALUES.put(RecordType.VESSEL, "Vessel");
	}

	private final List<String> vigilanceHeaders;
	private final Map<Long, Optional<String>> officialDatesForRecords;
	private final List<String> listOfIsinCodeReplaceName;

	public VigilanceExportFormatWriter(GeneratedFileWriter fileWriter,
										Map<Long, Optional<String>> officialDatesForRecords,
										String[] importOfIsinCodeReplaceName) {
		super(fileWriter);
		this.vigilanceHeaders =Arrays.asList(HEADER.split(";"));
		this.officialDatesForRecords = officialDatesForRecords;
		this.listOfIsinCodeReplaceName = Arrays.asList(importOfIsinCodeReplaceName);
	}

	@Override
	public void writeHeader() {
		log.info("GENERATING: VIGILANCE {}", fileWriter.getFileFormat());
		if (fileWriter.getFileFormat().getFileExtension() == FileExportExtension.txt) {
			return;
		}

		for (String header : vigilanceHeaders) {
			fileWriter.addUnqotedStringCell(header);
		}

		fileWriter.writeLine();
	}

	@Override
	public void writeElement(ExportPageType pageType, ExportElementData exportElementData, FileExportData fileExportData) {
		RegularExportElementData rv = (RegularExportElementData) exportElementData;
		writeContent(rv, officialDatesForRecords, fileWriter);
		log.debug("DONE");
	}

	private void writeContent(RegularExportElementData rv, Map<Long, Optional<String>> officialDatesMap, GeneratedFileWriter file) {
		Optional<String> officialDateOpt = officialDatesMap.get(rv.getRecord().getId());
		writeRecord(rv, officialDateOpt, file);

		rv.getRecord().getAliases().stream().sorted(Comparator.comparing(Alias::getReglissReference)).forEach(t -> writeAlias(rv, t, officialDateOpt, file));
	}

	private void writeAlias(RegularExportElementData rv, Alias alias, Optional<String> officialDateOpt, GeneratedFileWriter file) {
		file.addCell(ExportFormatters.getSanctionType(rv.getVersion().getList().getType()));
		file.addCell(rv.getRecord().getReglissReference());
		file.addCell(alias.getReglissReferenceSuffix(), MAX_FIELD_LENGTH);
		file.addCell(ExportFormatters.toUpperCase(rv.getRecord().getFullName()), MAX_FIELD_LENGTH);
		file.addCell(ExportFormatters.toUpperCase((alias.getReglissReferenceSuffix() != null) ? alias.getComputedFullName() : StringUtils.EMPTY));

		file.addCell(StringUtils.EMPTY);
		file.addCell(StringUtils.EMPTY);
		file.addCell(StringUtils.EMPTY);
		file.addCell(getRecordTypeValue(rv.getRecord()));
		file.addCell(rv.getVersion().getList().getRegulatorOrInternalPolicy().getLabel());
		file.addCell(officialDateOpt.map(dateStr -> ExportFormatters.formatDateToSpecificPattern(dateStr)).orElse(null));
		file.writeLine();
	}

	private void writeRecord(RegularExportElementData rv, Optional<String> officialDateOpt, GeneratedFileWriter file){
		Record record = rv.getRecord();
		file.addCell(record.getReglissReference(), MAX_FIELD_LENGTH);
		file.addCell(StringUtils.EMPTY);
		file.addCell(ExportFormatters.toUpperCase(getNameOrIsinValue(rv.getVersion(),record)), MAX_FIELD_LENGTH);
		file.addCell(StringUtils.EMPTY);
		file.addCell(ExportFormatters.getBirthDatesWithAdditionlInfoStream(record),MAX_DOB_LENGTH);
		file.addCell(ExportFormatters.getBirthPlaceCountryStream(record).limit(Integer.MAX_VALUE));
		file.addCell(AdditionalInfoFormatter.getAdditionalInformation(rv, 0, 0, FileExportFormat.VIGILANCE));
		file.addCell(getAddresses(record), MAX_FIELD_LENGTH);
		file.addCell(ExportFormatters.getCitizenshipStream(record, Integer.MAX_VALUE));
		file.addCell(getRecordTypeValue(record));
		file.addCell(rv.getVersion().getList().getRegulatorOrInternalPolicy().getLabel(), MAX_FIELD_LENGTH);
		file.addCell(officialDateOpt.map(dateStr -> ExportFormatters.formatDateToSpecificPattern(dateStr)).orElse(null));
		file.writeLine();
	}

	private String getFullPrimaryName(Record record) {
		PersonRecord personRecord = NullObjectUtils.getPersonRecordIfAny(record);
		return Stream.of(
			personRecord.getTitle(), personRecord.getFirstName(), personRecord.getMiddleName(),
			personRecord.getLastName(), personRecord.getSuffix()
		).filter(StringUtils::isNotEmpty)
			.collect(joining(ExportFormatters.SPACE_DELIMITER));
	}

	private boolean isPersonRecord(Record record) { return record.getType() == RecordType.PERSON; }

	private String getNameOrIsinValue(Version version, Record record) {
		return (isPersonRecord(record)) ? getFullPrimaryName(record):
				getLastNameOrIsinCondition(version, record, listOfIsinCodeReplaceName).orElse(record.getName());
	}

	private String getRecordTypeValue(Record record) {
		String value = RECORD_TYPE_VALUES.get(record.getType());
		if (record.getType() == null) {
			return "Unknown";
		}

		return (value != null) ? value : record.getType().name();
	}


	private String getAddresses(Record record) {
		if (!(record instanceof AddressContainer)) {
			return "";
		}

		AddressContainer addressContainer = (AddressContainer) record;
		return addressContainer.getAddresses().stream()
				.sorted(Comparator.comparing(Address::getAddress, nullsLast(Comparator.naturalOrder())))
				.map(this::getCompleteAddress)
				.collect(joining(","));
	}

	private String getCompleteAddress(Address address) {
		return Stream.of(
				address.getAddress(),
				address.getZipCode(),
				address.getCity(),
				address.getState(),
				address.getCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).orElse(""))
			.filter(StringUtils::isNotEmpty)
			.collect(joining(" "));
	}

}
