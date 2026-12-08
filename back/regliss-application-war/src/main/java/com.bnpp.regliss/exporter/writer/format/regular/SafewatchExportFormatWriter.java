package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.batch.service.ExportPageType;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.ReferentialBusinessConcept;
import com.bnpp.regliss.entity.referential.record.RecordType;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.ExternalUrlFormatter;
import com.bnpp.regliss.exporter.writer.format.FileExportData;
import com.bnpp.regliss.utils.NullObjectUtils;
import com.bnpp.regliss.vo.export.ExportElementData;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.bnpp.regliss.exporter.writer.format.regular.ExportFormatters.getLastNameOrIsinCondition;
import static com.bnpp.regliss.exporter.writer.format.regular.StringTruncateCollector.toTruncatedString;
import static java.util.stream.Collectors.joining;

@Slf4j
public class SafewatchExportFormatWriter extends RegularExportFormatWriter {

	public static final int NUMBER_OF_ADDRESSES = 7;
	public static final int NUMBER_OF_NATIONALITIES = 3;
	public static final int NUMBER_OF_BIOGRAPHIES = 4;
	public static final int NUMBER_OF_IDENTITY_DOCUMENTS = 4;
	public static final int NUMBER_OF_ALIASES = 100;
	public static final int NUMBER_OF_PROGRAMS = 4;
	private static final String UNKNOWN = "Unknown";
	private static final EnumMap<RecordType, String> RECORD_TYPE_VALUES = new EnumMap<>(RecordType.class);

	static {
		RECORD_TYPE_VALUES.put(RecordType.PERSON, "Individual");
		RECORD_TYPE_VALUES.put(RecordType.ENTITY, "Group");
		RECORD_TYPE_VALUES.put(RecordType.VESSEL, "Vessel");
		RECORD_TYPE_VALUES.put(RecordType.OTHER, UNKNOWN);
		RECORD_TYPE_VALUES.put(RecordType.COUNTRY, "Country");
		RECORD_TYPE_VALUES.put(RecordType.CITY, "City");
		RECORD_TYPE_VALUES.put(RecordType.SEAPORT, "Port");
		RECORD_TYPE_VALUES.put(RecordType.AIRPORT, "Airport");
	}

	private final ExternalUrlFormatter urlFormatter;
	private final List<String> listOfIsinCodeReplaceName;
	private final Map<Long, Optional<String>> officialDatesForRecords;

	public SafewatchExportFormatWriter(GeneratedFileWriter fileWriter,
										ExternalUrlFormatter urlFormatter,
										Map<Long, Optional<String>> officialDatesForRecords,
										String[] importOfIsinCodeReplaceName) {
		super(fileWriter);
		this.urlFormatter = urlFormatter;
		this.officialDatesForRecords = officialDatesForRecords;
		this.listOfIsinCodeReplaceName = Arrays.asList(importOfIsinCodeReplaceName);
	}

	@Override
	public void writeHeader() { log.info("GENERATING: SAFEWATCH"); }


	@Override
	public void writeElement(ExportPageType pageType, ExportElementData exportElementData, FileExportData fileExportData) {
		RegularExportElementData rv = (RegularExportElementData) exportElementData;
		writeContent(rv, officialDatesForRecords, fileWriter);
		log.debug("DONE");
	}

	private void writeContent(RegularExportElementData rv, Map<Long, Optional<String>> map, GeneratedFileWriter file) {
		file.addCell(ExportFormatters.getSanctionType(rv.getVersion().getList().getType()), 1);//to be updated
		file.addCell(rv.getVersion().getListAndVersionReference(), 9);
		file.addCell(map.get(rv.getRecord().getId()).map(dateStr -> ExportFormatters.formatDate(dateStr, ExportFormatters.DATE_FORMAT)).orElse(null), 10);
		file.addCell(ExportFormatters.formatDate(rv.getVersion().getStartDate(), ExportFormatters.DATE_FORMAT), 10);
		addElementProperties(rv.getVersion(), rv.getRecord(), file);
		addAliases(rv.getRecord(), file);
		addOtherInfo(rv, rv.getRecord(), file);
		addAddresses(rv.getRecord(), file);
		addNationalities(rv.getRecord(), file);
		addIdentityDocuments(rv.getRecord(), file);
		addParticularProperties(rv.getRecord(), file);
		file.addCell(rv.getVersion().getList().getRegulatorOrInternalPolicy().getLabel(), 1016);
		addPrograms(rv.getRecord(), file);
		file.addCell(urlFormatter.getRecordUrls(rv), 1024);
		file.writeLine();
	}

	private void addElementProperties(Version version, Record record, GeneratedFileWriter file) {
		file.addCell(RECORD_TYPE_VALUES.get(record.getType()), 20);
		file.addCell(record.getId(), 20);
		file.addCell(record.getExternalReference(), 20);
		file.addCell(record.getReglissReference(), 20);
		file.addCell(getPersonFirstName(record, 255));
		file.addCell(ExportFormatters.toUpperCase(getLastNameOrIsinValue(version, record)), 255);
	}

	private String getLastNameOrIsinValue(Version version, Record record) {
		return (record.getType() == RecordType.PERSON) ?
				NullObjectUtils.getPersonRecordIfAny(record).getLastName():
				getLastNameOrIsinCondition(version, record, listOfIsinCodeReplaceName).orElse(record.getName());
	}

	private String getPersonFirstName(Record record,int maxLength) {
		String[] inputs = new String[] {ExportFormatters.toUpperCase(getPersonForename(NullObjectUtils.getPersonRecordIfAny(record)))};
		return Stream.of(inputs).collect(StringTruncateCollector.toTruncatedString(";", maxLength));
	}

	private String getPersonForename(PersonRecord person) {
		return ExportFormatters.joinStrings(person.getFirstName(), person.getMiddleName());
	}

	private void addAliases(Record record, GeneratedFileWriter file) {
		Iterator<Alias> aliasIterator = record.getAliases().stream()
				.sorted(Comparator.comparing(Alias::getId))
				.collect(Collectors.toList())
				.iterator();

		for(int i = 0 ; i < NUMBER_OF_ALIASES; i++) {
			Alias alias = new Alias();
			if(aliasIterator.hasNext()){
				alias = aliasIterator.next();
			}

			if (record.getType() == RecordType.PERSON) {
				file.addCell(ExportFormatters.toUpperCase(ExportFormatters.joinStrings(alias.getFirstName(), alias.getMiddleName())), 255);
				file.addCell(ExportFormatters.toUpperCase(ExportFormatters.joinStrings(alias.getLastName())), 255);
			} else {
				file.addCell(StringUtils.EMPTY);
				file.addCell(ExportFormatters.toUpperCase(ExportFormatters.joinStrings(alias.getFullName())), 255);
			}
		}
	}


	private void addOtherInfo(RegularExportElementData rv, Record record, GeneratedFileWriter file) {
		file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getTitle());
		file.addCell(ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getBiographyDatesOfType(record, ReferentialBusinessConcept.DATE_TYPE_DATE_OF_BIRTH)
				.limit(NUMBER_OF_BIOGRAPHIES)).collect(toTruncatedString(",", 128)));
		file.addCell(ExportFormatters.getBirthPlaceCountryStream(record).limit(NUMBER_OF_BIOGRAPHIES).collect(toTruncatedString(ExportFormatters.POB_DELIMITER, 128)));
		file.addCell(AdditionalInfoFormatter.getAdditionalInformation(rv,NUMBER_OF_BIOGRAPHIES, NUMBER_OF_ADDRESSES, FileExportFormat.SAFEWATCH));
		file.addCell(record.getComments(), 4000);
	}


	private void addAddresses(Record record, GeneratedFileWriter file) {
		Iterator<Address> addressIterator = Collections.emptyIterator();
		if (record instanceof AddressContainer) {
			AddressContainer addressContainer = (AddressContainer) record;
			addressIterator = addressContainer.getAddresses().stream()
					.sorted(Comparator.comparing(Address::getId))
					.collect(Collectors.toList())
					.iterator();
		}
		for(int i = 0 ; i < NUMBER_OF_ADDRESSES ; i++){
			Address address = new Address();
			if (addressIterator.hasNext()){
				address = addressIterator.next();
			}
			file.addCell(address.getAddress(), 256);
			file.addCell(address.getCity(), 64);
			file.addCell(address.getCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).orElse(""), 64);
// TODO: [GAP - lines not captured in screenshots, end of addAddresses loop/method not shown]

	private void addNationalities(Record record, GeneratedFileWriter file) {
		file.addCell(ExportFormatters.getNationalitiesStream(record, NUMBER_OF_NATIONALITIES), 12002);
		file.addCell(ExportFormatters.getCitizenshipStream(record, NUMBER_OF_NATIONALITIES), 12002);
	}

	private void addIdentityDocuments(Record record, GeneratedFileWriter file) {
		Iterator<IdentityDocument> identityDocumentIterator = record.getIdentityDocuments().stream()
				.sorted(Comparator.comparing(IdentityDocument::getId))
				.collect(Collectors.toList()).iterator();
		for(int i = 0 ; i < NUMBER_OF_IDENTITY_DOCUMENTS ; i++){
			IdentityDocument identityDocument = new IdentityDocument();
			if(identityDocumentIterator.hasNext()){
				identityDocument = identityDocumentIterator.next();
			}
			file.addCell(identityDocument.getTypeOpt(), 4000);
			file.addCell(identityDocument.getNumberOpt().orElse(""), 4000);
			file.addCell(identityDocument.getCountryOpt(), 4000);
			file.addCell(identityDocument.getIssuingDateOpt().map(date -> ExportFormatters.formatDate(date, ExportFormatters.DATE_FORMAT)).orElse(null), 4000);
			file.addCell(identityDocument.getExpirationDateOpt().map(date -> ExportFormatters.formatDate(date, ExportFormatters.DATE_FORMAT)).orElse(null), 4000);
		}
	}

	private void addParticularProperties(Record record, GeneratedFileWriter file) {
		file.addCell(NullObjectUtils.getVesselRecordIfAny(record).getImo(), 4000);
		file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getFlag())
				.map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 4000);
		file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getVesselType())
				.map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 4000);
		file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getOwner())
				.map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 4000);
		file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getTonnage())
				.map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 4000);
		file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getGrossTonnage())
				.map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 4000);

		file.addCell(NullObjectUtils.getEntityRecordIfAny(record).getBicCodes().stream().map(CodeBic::getCode).collect(joining(",")), 192);
	}

	private void addPrograms(Record record, GeneratedFileWriter file) {
		file.addCell(ExportFormatters.getPrograms(record, NUMBER_OF_PROGRAMS), 4000);
	}

}
