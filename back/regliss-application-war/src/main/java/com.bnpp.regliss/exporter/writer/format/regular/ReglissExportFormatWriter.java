package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.batch.service.ExportPageType;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.ReferentialBusinessConcept;
import com.bnpp.regliss.entity.referential.record.IdentityDocumentType;
import com.bnpp.regliss.entity.referential.record.RecordType;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.ExternalUrlFormatter;
import com.bnpp.regliss.exporter.writer.format.FileExportData;
import com.bnpp.regliss.utils.NullObjectUtils;
import com.bnpp.regliss.vo.export.ExportElementData;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.stream.Collectors;

import static com.bnpp.regliss.exporter.writer.format.regular.ExportFormatters.getLastNameOrIsinCondition;
import static com.bnpp.regliss.exporter.writer.format.regular.StringTruncateCollector.toTruncatedString;
import static java.util.stream.Collectors.joining;

@Slf4j
public class ReglissExportFormatWriter extends RegularExportFormatWriter {

    public static final int NUMBER_OF_ALIASES = 100;
    public static final int NUMBER_OF_BIOGRAPHIES = 4;
    public static final int NUMBER_OF_ADDRESSES = 7;
    public static final int NUMBER_OF_NATIONALITIES = 3;
    public static final int NUMBER_OF_IDENTITY_DOCUMENTS = 4;
    public static final int NUMBER_OF_PROGRAMS = 4;

    private static final EnumMap<RecordType, String> RECORD_TYPE_VALUES = new EnumMap<>(RecordType.class);

    static {
        RECORD_TYPE_VALUES.put(RecordType.PERSON, "Individual");
        RECORD_TYPE_VALUES.put(RecordType.ENTITY, "Group");
        RECORD_TYPE_VALUES.put(RecordType.VESSEL, "Vessel");
        RECORD_TYPE_VALUES.put(RecordType.OTHER, "Unknown");
        RECORD_TYPE_VALUES.put(RecordType.COUNTRY, "Country");
        RECORD_TYPE_VALUES.put(RecordType.CITY, "City");
        RECORD_TYPE_VALUES.put(RecordType.SEAPORT, "Port");
        RECORD_TYPE_VALUES.put(RecordType.AIRPORT, "Airport");
    }


    private final ExternalUrlFormatter urlFormatter;
    private final List<String> listOfIsinCodeReplaceName;
    private final Map<Long, Optional<String>> officialDatesForRecords;

    public ReglissExportFormatWriter(GeneratedFileWriter fileWriter,
                                      ExternalUrlFormatter urlFormatter,
                                      Map<Long, Optional<String>> officialDatesForRecords,
                                      String[] importOfIsinCodeReplaceName) {
        super(fileWriter);
        this.urlFormatter = urlFormatter;
        this.officialDatesForRecords = officialDatesForRecords;
        this.listOfIsinCodeReplaceName = Arrays.asList(importOfIsinCodeReplaceName);
    }


    @Override
    public void writeHeader() {
        log.info("GENERATING: REGLISS CSV");

    }

    @Override
    public void writeElement(ExportPageType pageType, ExportElementData exportElementData, FileExportData fileExportData) {
        RegularExportElementData rv = (RegularExportElementData) exportElementData;
        addListProperties(rv.getVersion(), fileWriter);
        addElementProperties(rv.getVersion(), rv.getRecord(), fileWriter);
        addAliases(rv.getRecord(), fileWriter);
        addOtherInfo(rv, rv.getRecord(), fileWriter);
        addAddresses(rv.getRecord(), fileWriter);
        addNationalities(rv.getRecord(), fileWriter);
        addIdentityDocuments(rv.getRecord(), fileWriter);
        addParticularProperties(rv.getRecord(), fileWriter);
        fileWriter.addCell(rv.getVersion().getList().getRegulatorOrInternalPolicy().getLabel(), 500);
        addPrograms(rv.getRecord(), fileWriter);
        fileWriter.addCell(urlFormatter.getRecordFrenchUrlWithLabel(rv), 1024);
        fileWriter.addCell(officialDatesForRecords.get(rv.getRecord().getId()).map(dateStr -> ExportFormatters.formatDate(dateStr, ExportFormatters.DATE_FORMAT))
                .orElse(null), 36);
        fileWriter.writeLine();
        log.debug("END");
    }

    private void addListProperties(Version version, GeneratedFileWriter file) {
        file.addCell(ExportFormatters.getSanctionType(version.getList().getType()), 1);//to be updated
        file.addCell(version.getListAndVersionReference(), 9);
        file.addCell(ExportFormatters.formatDate(version.getStartDate(), ExportFormatters.DATE_FORMAT), 16);
    }

    private void addElementProperties(Version version, Record record, GeneratedFileWriter file) {
        file.addCell(RECORD_TYPE_VALUES.get(record.getType()), 16);
        file.addCell(record.getExternalReference(), 20);
        file.addCell(record.getReglissReference(), 256);
        file.addCell(record.getFullName(), 300);
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getFirstName(), 300);
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getMiddleName(), 300);
        file.addCell(getLastNameOrIsinValue(version, record), 300);
    }

    private String getLastNameOrIsinValue(Version version, Record record) {
        return getLastNameOrIsinCondition(version, record, listOfIsinCodeReplaceName)
                .orElse(NullObjectUtils.getPersonRecordIfAny(record).getLastName());
    }

    private void addAliases(Record record, GeneratedFileWriter file) {
        Iterator<Alias> aliasIterator = record.getAliases().stream()
                .sorted(Comparator.comparing(Alias::getId))
                .collect(Collectors.toList())
                .iterator();

        for (int i = 0; i < NUMBER_OF_ALIASES; i++) {
            Alias alias = new Alias();
            if (aliasIterator.hasNext()) {
                alias = aliasIterator.next();
            }
            file.addCell(getExternalReference(alias.getExternalReference(), alias.getReglissReference()), 100);
            file.addCell(alias.getReglissReference(), 100);
            file.addCell(alias.getComputedFullName(), 100);
            file.addCell(alias.getFirstName(), 100);
            file.addCell(alias.getMiddleName(), 100);
            file.addCell(alias.getLastName(), 100);
            file.addCell(alias.getTypeOpt().map(ExportFormatters::mapAliasType).orElse(null), 16);
        }
    }

    private void addOtherInfo(RegularExportElementData rv, Record record, GeneratedFileWriter file) {
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getTitle(), 300);
        file.addCell(ExportFormatters.getBiographyDatesOfType(record, ReferentialBusinessConcept.DATE_TYPE_DATE_OF_BIRTH).limit(NUMBER_OF_BIOGRAPHIES), 300);
        file.addCell(ExportFormatters.getBirthPlaceCountryStream(record).limit(NUMBER_OF_BIOGRAPHIES).collect(toTruncatedString(ExportFormatters.POB_DELIMITER, 600)));
        file.addCell(AdditionalInfoFormatter.getAdditionalInformation(rv, NUMBER_OF_BIOGRAPHIES, NUMBER_OF_ADDRESSES, FileExportFormat.REGLISS));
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
        for (int i = 0; i < NUMBER_OF_ADDRESSES; i++) {
            Address address = new Address();
            if (addressIterator.hasNext()) {
                address = addressIterator.next();
            }
            file.addCell(address.getAddress(), 300);
            file.addCell(address.getZipCode(), 100);
            file.addCell(address.getState(), 100);
            file.addCell(address.getCity(), 100);
            file.addCell(address.getCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).orElse(""), 100);
        }
    }

    private void addNationalities(Record record, GeneratedFileWriter file) {
        file.addCell(ExportFormatters.getNationalitiesStream(record, NUMBER_OF_NATIONALITIES), 762);
        file.addCell(ExportFormatters.getCitizenshipStream(record, NUMBER_OF_NATIONALITIES), 762);
    }

    private void addIdentityDocuments(Record record, GeneratedFileWriter file) {
        Iterator<IdentityDocument> identityDocumentIterator = record.getIdentityDocuments().stream()
                .sorted(Comparator.comparing(IdentityDocument::getId))
                .collect(Collectors.toList()).iterator();

        for (int i = 0; i < NUMBER_OF_IDENTITY_DOCUMENTS; i++) {
            IdentityDocument identityDocument = new IdentityDocument();
            if (identityDocumentIterator.hasNext()) {
                identityDocument = identityDocumentIterator.next();
            }
            file.addCell(identityDocument.getTypeOpt().map(IdentityDocumentType::getLabel).orElse(""), 600);
            file.addCell(identityDocument.getNumberOpt().orElse(""), 600);
            file.addCell(identityDocument.getCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).orElse(""), 600);
            file.addCell(identityDocument.getIssuingDateOpt().map(date -> ExportFormatters.formatDate(date, ExportFormatters.DATE_FORMAT)).orElse(null), 600);
            file.addCell(identityDocument.getExpirationDateOpt().map(date -> ExportFormatters.formatDate(date, ExportFormatters.DATE_FORMAT)).orElse(null), 600);
        }
    }


    private void addParticularProperties(Record record, GeneratedFileWriter file) {
        file.addCell(NullObjectUtils.getVesselRecordIfAny(record).getImo(), 72);

        file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getFlag())
                .map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 300);
        file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getVesselType())
                .map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 300);
        file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getOwner())
                .map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 300);
        file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getTonnage())
                .map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 126);
        file.addCell(Optional.ofNullable(NullObjectUtils.getVesselRecordIfAny(record).getGrossTonnage())
                .map(x -> x.replace(ExportFormatters.VESSEL_DELIMITER, ExportFormatters.VESSEL_DELIMITER_REPLACEMENT)).orElse(null), 126);

        file.addCell(NullObjectUtils.getEntityRecordIfAny(record).getBicCodes().stream().map(CodeBic::getCode).collect(joining(",")), 72);
    }

    private void addPrograms(Record record, GeneratedFileWriter file) {
        file.addCell(ExportFormatters.getPrograms(record, NUMBER_OF_PROGRAMS), 1026);
    }

    private String getExternalReference(String externalReference, String reglissReference) {
        Optional<String> opt = Optional.ofNullable(externalReference);
        return opt.orElse(reglissReference);
    }
}
