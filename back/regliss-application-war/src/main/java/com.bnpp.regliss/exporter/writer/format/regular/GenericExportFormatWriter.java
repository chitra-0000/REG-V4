package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.batch.service.ExportPageType;
import com.bnpp.regliss.entity.ImportFileType;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.ReferentialBusinessConcept;
import com.bnpp.regliss.entity.referential.Scope;
import com.bnpp.regliss.entity.referential.record.*;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.ExternalUrlFormatter;
import com.bnpp.regliss.exporter.writer.format.FileExportData;
import com.bnpp.regliss.utils.FormatDateUtil;
import com.bnpp.regliss.utils.NullObjectUtils;
import com.bnpp.regliss.vo.AddModSupCountLine;
import com.bnpp.regliss.vo.export.ExportElementData;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static com.bnpp.regliss.entity.referential.ReferentialBusinessConcept.*;
import static com.bnpp.regliss.exporter.writer.format.regular.ExportFormatters.*;
import static java.util.stream.Collectors.joining;
import static org.apache.commons.lang.StringUtils.isNotBlank;

@Slf4j
public class GenericExportFormatWriter extends RegularExportFormatWriter {
    public static final String HEADER="List and Version published,Version Application Date,Version number of main records,Version number of main record added,Version number of main record modified," +
            "Version number of main record suppressed,Version number of aliases,Version number of aliases added,Version number of aliases modified,Version number of aliases suppressed,List Label,Type of list," +
            "List Category,Scope of the list,Geographic Data,Designation Type of record,Designation External Reference,Designation REGLISS ID,Designation Full Name,Designation Entry Date," +
            "Designation Sanctions Program Name,Designated Person Title,Designated Person First name,Designated Person Middle name,Designated Person Last name,Designated Person Gender," +
            "Designated Person Birth date,Designated Person Birth place,Designated Person Deceased Date,Designated Entity Date of registration,Designated Entity Cessation Date," +
            "Designation Number of Alias,Designation Type of alias #1,Designation REGLISS Reference of alias #1,Designation Full name of alias #1,Designation First name of alias #1," +
            "Designation Middle name of alias #1,Designation Last name of alias #1,Designation Quality of alias #1,Designation Profile complement,Designation Number of Addresses," +
            "Designation Address #1,Designation Address Zip code #1,Designation Address City #1,Designation Address State #1,Designation Address Country #1,Designation Country of residence," +
            "Designation Country of citizenship,Designation Country of Jurisdiction,Designation Country of Registration,Designation Type of document #1,Designation Document number" +
            "Designation Document Issue date #1,Designation Document Expiration date #1,Designation Country of document #1,Designated Vessel's IMO code,Designated Vessel's Number #1," +
            "Designated Vessel's Type,Designated Vessel's owner,Designated Vessel's tonnage,Designated Vessel's gross tonnage,Designated Vessel's Call Sign,Designated Entity BIC Code," +
            "Designation Address Zip code #2,Designation Address #2,Designation Address City #2,Designation Address State #2,Designation Address Country #2,Designation Address #3,Designation Address Zip code #3," +
            "Designation Address State #4,Designation Address Country #4,Designation Address #4,Designation Address Zip code #4,Designation Address City #4," +
            "Designation Address Country #5,Designation Address #6,Designation Address Zip code #6,Designation Address City #6,Designation Address State #6,Designation Address Country #6," +
            "Designation Address #7,Designation Address Zip code #7,Designation Address City #7,Designation Address State #7,Designation Address Country #7,Designation Type of document #2," +
            "Designation Document number #2,Designation Document Issue date #2,Designation Document Expiration date #2,Designation Country of document #2,Designation Type of document #3," +
            "Designation Document number #3,Designation Document Issue date #3,Designation Document Expiration date #3,Designation Country of document #3,Designation Type of document #4," +
            "Designation Document number #4,Designation Document Issue date #4,Designation Document Expiration date #4,Designation Country of document #4";
    public static final String ALIAS_HEADER_FORMAT="Designation Type of alias #,Designation REGLISS Reference of alias #,Designation Full name of alias #,Designation First name of alias #," +
            "Designation Middle name of alias #,Designation Last name of alias #,Designation Quality of alias #";
    public static final int NUMBER_OF_ALIASES = 150;
    public static final int NUMBER_OF_ADDRESSES = 7;
    public static final int NUMBER_OF_IDENTITY_DOCUMENTS = 4;
    public static final int NUMBER_OF_PROGRAMS = 4;

    private static final EnumMap<RecordType, String> RECORD_TYPE_VALUES = new EnumMap<>(RecordType.class);

    static {
        RECORD_TYPE_VALUES.put(RecordType.AIRPORT, "Airport");
        RECORD_TYPE_VALUES.put(RecordType.CITY, "City");
        RECORD_TYPE_VALUES.put(RecordType.COUNTRY, "Country");
        RECORD_TYPE_VALUES.put(RecordType.ENTITY, "Entity");
        RECORD_TYPE_VALUES.put(RecordType.PERSON, "Individual");
        RECORD_TYPE_VALUES.put(RecordType.OTHER, "Other");
        RECORD_TYPE_VALUES.put(RecordType.SEAPORT, "Seaport");
        RECORD_TYPE_VALUES.put(RecordType.VESSEL, "Vessel");
    }

    private static final EnumMap<Scope, String> LIST_SCOPE_VALUES = new EnumMap<>(Scope.class);

    static {
        LIST_SCOPE_VALUES.put(Scope.GROUP, "Group");
        LIST_SCOPE_VALUES.put(Scope.LOCAL, "Local");
    }
    private final ExternalUrlFormatter urlFormatter;
    private final List<String> genericHeaders;
    private final List<String> aliasHeaders;
    private final Map<Long, AddModSupCountLine> aliasStatForVersions;

    public GenericExportFormatWriter(GeneratedFileWriter fileWriter,
                                      ExternalUrlFormatter urlFormatter,
                                      Map<Long, AddModSupCountLine> aliasStatForVersions) {
        super(fileWriter);
        this.urlFormatter = urlFormatter;
        this.genericHeaders = Arrays.asList(HEADER.split(","));
        this.aliasHeaders = Arrays.asList(ALIAS_HEADER_FORMAT.split(","));
        this.aliasStatForVersions=aliasStatForVersions;
    }

    @Override
    public void writeHeader() {
        log.info("GENERATING: GENERIC CSV - headers");
        for (String header : genericHeaders) {
            fileWriter.addUnqotedStringCell(header);
        }
        /*Count starts from 2 as the first alias is not placed in this sequence of ending alias headers*/
        int startingAliasHeaderIndex = 2;
        for (int i = startingAliasHeaderIndex; i<=NUMBER_OF_ALIASES; i++){
            for (String header : aliasHeaders) {
                fileWriter.addUnqotedStringCell(header+i);
            }
        }
        fileWriter.writeLine();
    }

    @Override
    public void writeElement(ExportPageType pageType, ExportElementData exportElementData, FileExportData fileExportData) {
        RegularExportElementData rv = (RegularExportElementData) exportElementData;
        addListProperties(rv.getVersion(), fileWriter);
        addElementProperties(rv.getRecord(),rv.getVersion(), fileWriter);
        addOtherInfo(rv.getRecord(), fileWriter);
        // Designation Number of Alias
        fileWriter.addCell(rv.getRecord().getAliases().size());
        addAliases(rv.getRecord(), fileWriter, 1); //NUMBER_OF_ALIASES -> N3
        // Designation Profile complement
        //Remarks:xxx; Additional Informations:xxx; Notes:xxx
        addProfileComplement(rv.getRecord(),rv.getVersion(),fileWriter);
        fileWriter.addCell(rv.getRecord().getAddresses().size());
        addAddresses(rv.getRecord(), fileWriter, 1); //NUMBER_OF_ADDRESSES -> N1
        addNationalities(rv.getRecord(), fileWriter);
        addIdentityDocuments(rv.getRecord(), fileWriter, 1); //NUMBER_OF_IDENTITY_DOCUMENTS -> N2
        addVesselProperties(rv.getRecord(), fileWriter);
        addRecordMandatoryCodes(rv.getRecord(), fileWriter);
        // URL to Designation record details
        fileWriter.addCell(urlFormatter.getRecordEnglishUrl(rv.getRecord(),
            rv.getVersion().getList().getConfidentiality()));
        addAdditionalInformation(rv.getRecord(), fileWriter);
        addAddresses(rv.getRecord(), fileWriter, removeFirstElement(NUMBER_OF_ADDRESSES));
        addIdentityDocuments(rv.getRecord(), fileWriter, removeFirstElement(NUMBER_OF_IDENTITY_DOCUMENTS));
        addAliases(rv.getRecord(), fileWriter, removeFirstElement(NUMBER_OF_ALIASES));
        fileWriter.writeLine();
        log.debug("END");
    }

    private void addProfileComplement(Record record, Version version, GeneratedFileWriter fileWriter) {
        StringBuilder profileCmplement = new StringBuilder();
        if (!(version.getImportFileType().name().equals(ImportFileType.DOW_JONES_WATCHLIST.name()))){
            addAddInfoSection(profileCmplement, "SanProgId: ", getSanctionReferences(record));
        }
        addAddInfoSection(profileCmplement, "Remarks:",record.getComments());
        addAddInfoSection(profileCmplement, "Additional Informations:",record.getAdditionalInfo());
        addAddInfoSection(profileCmplement, "Notes:",record.getDowJonesNotes());
        addAddInfoSection(profileCmplement, "LastMod:",record.getSynthesisModDate());
        addAddInfoSection(profileCmplement, "Instruction:",record.getInstruction());
        fileWriter.addCell(profileCmplement.toString());
    }

    private String getSanctionReferences(Record r) {
        return r.getPrograms().stream().map(t-> joinStrings(t.getLabelOpt().orElse(""))).collect(joining(", "));
    }

    private static void addAddInfoSection(StringBuilder info, String header, String value) {
        if (isNotBlank(value)) {
            if(info.length()>0){
                info.append(" ");
            }
            info.append(header).append(value);
        }
    }

    private void addListProperties(Version version, GeneratedFileWriter file) {
        file.addCell(version.getListAndVersionReference());
        file.addCell(ExportFormatters.formatDate(version.getStartDate(), ExportFormatters.DATE_FORMAT));
        file.addCell(version.getComputedRecordNumbers().getTotal());
        file.addCell(version.getComputedRecordNumbers().getAdd());
        file.addCell(version.getComputedRecordNumbers().getMod());
        file.addCell(version.getComputedRecordNumbers().getSup());
        file.addCell(version.getComputedRecordNumbers().getStrong() + version.getComputedRecordNumbers().getWeak());
        file.addCell(aliasStatForVersions.get(version.getId()).getAddCount());
        file.addCell(aliasStatForVersions.get(version.getId()).getModCount());
        file.addCell(aliasStatForVersions.get(version.getId()).getSupCount());
        file.addCell(version.getList().getName());
        file.addCell(version.getList().getType().getLabel());
        file.addCell(version.getList().getListCategory());
        file.addCell(LIST_SCOPE_VALUES.get(version.getList().getScope()));
        file.addCell(version.getList().getGeographicData()!=null?version.getList().getGeographicData().getLabel():"");
    }

    private void addElementProperties(Record record,Version version, GeneratedFileWriter file) {
        file.addCell(RECORD_TYPE_VALUES.get(record.getType()));
        file.addCell(record.getExternalReference());
        file.addCell(record.getReglissReference());
        if(record.getType() == RecordType.PERSON) {
            PersonRecord person = (PersonRecord) record;
            file.addCell( Stream.of( person.getFirstName(), person.getMiddleName(), person.getLastName(), person.getSuffix())
                    .filter(StringUtils::isNotEmpty)
                    .collect(joining(" ")));
        } else {
            file.addCell(record.getFullName());
        }
        if (version.getImportFileType().name().equals(ImportFileType.DOW_JONES_WATCHLIST.name())
                ||
                version.getImportFileType().name().equals(ImportFileType.DOW_JONES_CORE.name())
                ||
                version.getImportFileType().name().equals(ImportFileType.DOW_JONES_AME.name())
        ) {
            if (!record.getSanctionReferences().isEmpty()) {
                Set<LocalDate> sanctionSinceDate=record.getSanctionReferences().stream().filter(sr -> ExportFormatters.getFormatedDateForExport(sr.getSinceDateStr())!=null)
                        .map(sr -> ExportFormatters.getFormatedDateForExport(sr.getSinceDateStr())).collect(Collectors.toSet());
                if (!StringUtils.isEmpty(record.getStartDateStr()) && ExportFormatters.getFormatedDateForExport(record.getStartDateStr())!=null) {
                    sanctionSinceDate.add(ExportFormatters.getFormatedDateForExport(record.getStartDateStr()));
                }
                Optional<LocalDate> date = sanctionSinceDate.stream().min(Comparator.comparing(LocalDate::toEpochDay));
                String sanctionDate = "";
                if (date.isPresent()) {
                    sanctionDate = date.get().toString();
                }
                file.addCell(ExportFormatters.formatDateToSpecificPattern(sanctionDate));
            } else {
                file.addCell(record.getStartDateStr());
            }
        } else {
            file.addCell(record.getStartDateStr());
        }
        file.addCell(ExportFormatters.getProgramsForGenericExport(record), 1024);
    }

    private void addOtherInfo(Record record, GeneratedFileWriter file) {
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getTitle());
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getFirstName());
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getMiddleName());
        file.addCell(NullObjectUtils.getPersonRecordIfAny(record).getLastName());
        file.addCell(GenericFormatters.getPersonGender(record));
        //Designated place and birth
        file.addCell(ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getBiographyDatesOfType(record, DATE_TYPE_DATE_OF_BIRTH)).collect(joining(",")));
        file.addCell(ExportFormatters.getBirthPlaceCountryStream(record).collect(joining("/")));
        //Designated deceased, registration and cessation
        file.addCell(ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getBiographyDatesOfType(record, DATE_TYPE_DATE_OF_DEATH)).collect(joining(",")));
        file.addCell(ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getDateDetail(record, DATE_TYPE_DATE_OF_REGISTRATION)).collect(joining(",")));
        file.addCell(ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getDateDetail(record, DATE_TYPE_DATE_OF_CESSATION)).collect(joining(",")));
    }

    private void addAliases(Record record, GeneratedFileWriter file, int numberOfAliases) {
        Iterator<Alias> aliasIterator = record.getAliases().stream()
                .sorted(Comparator.comparing(Alias::getId))
                .skip(numberOfAliases > 1 ? 1 : 0)
                .collect(Collectors.toList())
                .iterator();
        IntStream.range(0, numberOfAliases).forEach(i -> {
            Alias alias = new Alias();
            if(aliasIterator.hasNext()){
                alias = aliasIterator.next();
            }
            file.addCell(alias.getTypeOpt().map(ExportFormatters::mapAliasType).orElse(null));
            file.addCell(alias.getReglissReference());
            file.addCell(getComputedFullName(alias));
            file.addCell(alias.getFirstName());
            file.addCell(alias.getMiddleName());
            file.addCell(alias.getLastName());
            file.addCell(alias.getQualityOpt().map(this::mapAliasQuality).orElse(null));
        });
    }

    private String mapAliasQuality(AliasQuality aliasQuality){
        if(ReferentialBusinessConcept.ALIAS_QUALITY_WEAK_REC.equals(aliasQuality.getBusinessConcept())){
            return "Weak";
        }
        return aliasQuality.getLabel();
    }

    private String getComputedFullName(Alias alias) {
        String computedFullName = Stream.of(alias.getFirstName(), alias.getMiddleName(), alias.getLastName())
                .filter(StringUtils::isNotEmpty)
                .collect(joining(" "));
        if (StringUtils.isEmpty(computedFullName) && StringUtils.isNotEmpty(alias.getFullName())) {
            computedFullName = alias.getFullName();
        }
        return computedFullName;
    }

    private void addAddresses(Record record, GeneratedFileWriter file, int numberOfAddresses) {
        Iterator<Address> addressIterator = record.getAddresses().stream()
                .sorted(Comparator.comparing(Address::getId))
                .skip(numberOfAddresses > 1 ? 1 : 0)
                .collect(Collectors.toList())
                .iterator();
        IntStream.range(0, numberOfAddresses).forEach(i -> {
            Address address = new Address();
            if(addressIterator.hasNext()){
                address = addressIterator.next();
            }
            file.addCell(address.getAddress());
            file.addCell(address.getZipCode());
            file.addCell(address.getCity());
            file.addCell(address.getState());
            file.addCell(address.getCountryOpt().map(Country::getLabel).orElse(""));
        });
    }

    private void addNationalities(Record record, GeneratedFileWriter file) {
        file.addCell(getCountryStream(record, ReferentialBusinessConcept.COUNTRY_TYPE_RESIDENCE).findFirst().orElse(""));
        file.addCell(getCountryStream(record, ReferentialBusinessConcept.COUNTRY_TYPE_CITIZENSHIP).findFirst().orElse(""));
        file.addCell(getCountryStream(record, ReferentialBusinessConcept.COUNTRY_TYPE_JURISDICTION).findFirst().orElse(""));
        file.addCell(getCountryStream(record, ReferentialBusinessConcept.COUNTRY_TYPE_REGISTRATION).findFirst().orElse(""));
    }

    private void addIdentityDocuments(Record record, GeneratedFileWriter file, int numberOfIdentityDocuments) {
        Iterator<IdentityDocument> aliasesIterator = record.getIdentityDocuments().stream()
                .sorted(Comparator.comparing(IdentityDocument::getId))
                .skip(numberOfIdentityDocuments > 1 ? 1 : 0)
                .collect(Collectors.toList())
                .iterator();
        IntStream.range(0, numberOfIdentityDocuments).forEach(i -> {
            IdentityDocument identityDocument = new IdentityDocument();
            if(aliasesIterator.hasNext()){
                identityDocument = aliasesIterator.next();
            }
            file.addCell(identityDocument.getTypeOpt().map(IdentityDocumentType::getLabel).orElse(""));
            file.addCell(identityDocument.getNumberOpt().orElse(""));
            file.addCell(Optional.ofNullable(identityDocument.getIssuingDateStr()).map(ExportFormatters::getCleanDate).orElse(null));
            file.addCell(Optional.ofNullable(identityDocument.getExpirationDateStr()).map(ExportFormatters::getCleanDate).orElse(null));
            file.addCell(identityDocument.getCountryOpt().map(Country::getLabel).orElse(""));
        });
    }

    private void addVesselProperties(Record record, GeneratedFileWriter file) {
        file.addCell(NullObjectUtils.getVesselRecordIfAny(record).getImo());

        file.addCell(parseVesselRecordIfAny(NullObjectUtils.getVesselRecordIfAny(record).getFlag()));
        file.addCell(parseVesselRecordIfAny(NullObjectUtils.getVesselRecordIfAny(record).getVesselType()));
        file.addCell(parseVesselRecordIfAny(NullObjectUtils.getVesselRecordIfAny(record).getOwner()));
        file.addCell(parseVesselRecordIfAny(NullObjectUtils.getVesselRecordIfAny(record).getTonnage()));
        file.addCell(parseVesselRecordIfAny(NullObjectUtils.getVesselRecordIfAny(record).getGrossTonnage()));
        file.addCell(parseVesselRecordIfAny(NullObjectUtils.getVesselRecordIfAny(record).getCallSign()));
    }

    private String parseVesselRecordIfAny(String record) {
        return Optional.ofNullable(record)
                .map(x -> x.replace(VESSEL_DELIMITER, VESSEL_DELIMITER_REPLACEMENT)).orElse(null);
    }

    private void addRecordMandatoryCodes(Record record, GeneratedFileWriter file) {
        //bic, iban, isin, cusio, url record details
        file.addCell(NullObjectUtils.getEntityRecordIfAny(record).getBicCodes().stream().map(CodeBic::getCode).collect(joining(",")));
        file.addCell(NullObjectUtils.getEntityRecordIfAny(record).getIbanCodes().stream().map(CodeIban::getCode).collect(joining(",")));
        file.addCell(NullObjectUtils.getEntityRecordIfAny(record).getIsinCodes().stream().map(CodeIsin::getCode).collect(joining(",")));
        file.addCell(NullObjectUtils.getEntityRecordIfAny(record).getCusipCodes().stream().map(CodeCusip::getCode).collect(joining(",")));
    }

    private void addAdditionalInformation(Record record, GeneratedFileWriter file) {
        file.addCell(GenericFormatters.joinStrings(
                GenericFormatters.getExtraAddressStream(record),
                GenericFormatters.getIdentityDocsStream(record)));
    }

    private int removeFirstElement(int numberOfAddresses) { return numberOfAddresses - 1; }

    private static class GenericFormatters {

        public static String getPersonGender(Record record) {
            return NullObjectUtils.getPersonRecordIfAny(record).getGenders()
                    .stream().findFirst().map(GenericFormatters::mapToGenderString).orElse("Not applicable");
        }

        public static String mapToGenderString(Gender gender) {
            if (gender.hasBusinessConcept(ReferentialBusinessConcept.GENDER_MALE)) {
                return "Male";
            }
            if (gender.hasBusinessConcept(ReferentialBusinessConcept.GENDER_FEMALE)) {
                return "Female";
            }
            if (gender.hasBusinessConcept(ReferentialBusinessConcept.GENDER_UNKNOWN)) {
                return "Unknown";
            }
            return "Not applicable";
        }

        //[ Adresses, Zip code, (Region, State or province), City, Country ]
        private static String getExtraAddressStream(Record record) {
            return record.getAddresses().stream().sorted(Comparator.comparing(Address::getId))
                    .skip(NUMBER_OF_ADDRESSES)
                    .map(e -> "Addl address: " +
                            joinStrings (
                                    mapAddressElement(e.getAddress()),
                                    mapAddressElement(e.getZipCode()),
                                    mapAddressElement(e.getState()),
                                    mapAddressElement(e.getCity()),
                                    e.getCountryOpt().map(Country::getLabel).orElse(""))
                    )
                    .filter(StringUtils::isNotEmpty)
                    .collect(joining(", "));
        }

        //[ Type of document, Document number, Country of document, Issue date, Expiration date ]
        private static String getIdentityDocsStream(Record record) {
            return record.getIdentityDocuments().stream().sorted(Comparator.comparing(IdentityDocument::getId))
                    .skip(NUMBER_OF_IDENTITY_DOCUMENTS)
                    .map(t -> "ID Document: " +
                            joinStrings(
                                    t.getTypeOpt().map(IdentityDocumentType::getLabel).orElse(""),
                                    t.getNumberOpt().orElse(""),
                                    t.getCountryOpt().map(Country::getLabel).orElse(""),
                                    t.getIssuingDateOpt().map(date -> ExportFormatters.formatDate(date, ExportFormatters.DATE_FORMAT)).orElse(null),
                                    t.getExpirationDateOpt().map(date -> ExportFormatters.formatDate(date, ExportFormatters.DATE_FORMAT)).orElse(null))
                    )
                    .filter(StringUtils::isNotEmpty)
                    .collect(joining(", "));
        }

        private static String joinStrings(String... strings) {
            return Stream.of(strings)
                    .filter(StringUtils::isNotEmpty)
                    .collect(joining(", "));
        }

        private static String mapAddressElement(String value) { return value == null ? "" : value; }
    }
}
