package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.batch.service.ExportPageType;
import com.bnpp.regliss.entity.ReglissList;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.ReferentialBusinessConcept;
import com.bnpp.regliss.entity.referential.record.AliasQuality;
import com.bnpp.regliss.entity.referential.record.RecordType;
import com.bnpp.regliss.exporter.writer.GeneratedFileWriter;
import com.bnpp.regliss.exporter.writer.format.ExternalUrlFormatter;
import com.bnpp.regliss.exporter.writer.format.FileExportData;
import com.bnpp.regliss.utils.NullObjectUtils;
import com.bnpp.regliss.vo.VersionNrStartDateVO;
import com.bnpp.regliss.vo.export.ExportElementData;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.bnpp.regliss.entity.referential.ReferentialBusinessConcept.*;
import static com.bnpp.regliss.exporter.writer.format.regular.FircosoftLastNameCompiler.lastNameCanBeCompiled;
import static com.bnpp.regliss.exporter.writer.format.regular.StringTruncateCollector.toTruncatedString;
import static java.lang.Math.min;
import static java.util.Arrays.asList;
import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toList;
import static org.apache.commons.lang.StringUtils.*;

@Slf4j
public class FircosoftExportFormatWriter extends RegularExportFormatWriter {
    private static final List<ReferentialBusinessConcept> DESIGNATION_TYPES = Stream.of(
            PROGRAM_TYPE_OFAC_PROGRAM_ID,
            PROGRAM_TYPE_EU_SANCTIONS_PROGRAME_INDICATOR,
            PROGRAM_TYPE_UN_PERMANENT_REFERENCE_NO,
            IDT_INTERNATIONAL_MARITIME_ORGANISATION_SHIP_NO).collect(toList());
    private final List<ColumnDefinition<RegularExportElementData>> columnsForTxt;
    private final List<ColumnDefinition<RecordAndAlias>> columnsForAlt;
    private final List<ColumnDefinition<RecordAndCrypto>> columnsForCrypto;
    private final List<ColumnDefinition<RecordAndAddress>> columnsForAdd;

    private static final String RECORD_NUMBER = "Record Number";
    private static final String LAST_NAME = "Last name";
    private static final String FIRST_NAME = "First name";
    private static final String MIDDLE_NAME = "Middle name";
    private static final String QUALITY_HEADER ="Quality";
    private final Set<String> fircoIdNotes;
    private final String cryptoRegex;
    private static final String PREFIX = "Digital Currency Address - ";


    private enum ColumnGroup {
        NAME(300);
        private final int groupMaxLength;

        ColumnGroup(int maxLength) { groupMaxLength = maxLength; }

    }

    private static class MutableInt {
        private int value;
    }


    public FircosoftExportFormatWriter(GeneratedFileWriter fileWriter,
                                        ExternalUrlFormatter urlFormatter,
                                        Map<Long, Set<VersionNrStartDateVO>> versionsInWhichTheRecordWasModified,Set<String> idNotes,String regex) {
        super(fileWriter);
        this.columnsForTxt = createColumnsForTxt(urlFormatter, versionsInWhichTheRecordWasModified);
        this.columnsForAlt = createColumnsForAlt();
        this.columnsForCrypto = createColumnsForCrypto();
        this.columnsForAdd = createColumnsForAdd();
        this.fircoIdNotes = idNotes;
        this.cryptoRegex = regex;
    }

    // TODO: [GAP - lines 85 not captured in screenshots]
    private List<ColumnDefinition<RegularExportElementData>> createColumnsForTxt(ExternalUrlFormatter urlFormatter, Map<Long, Set<VersionNrStartDateVO>> versionsInWhichTheRecordWasModified) {
        return asList(
                column("Record ID", 10, rv -> rv.getRecord().getRecordId()),
                column("Listed/Exception", 9, rv -> "Listed"), column("Enabled/Disabled", 1, rv -> "E"),
                column("Type", 1, rv -> getRecordTypeLetter(rv.getRecord())),
                column("Origin", 20, rv -> getFieldLimit(rv.getVersion().getList().getShortName().replaceAll("[ |,|;]", ""), 20)),
                column("Designation", 20, rv -> getFieldLimit(getDesignation(rv.getRecord()), 20)),
                column("Official reference", 64,
                        rv -> getFieldLimit(getLastOfficialReference(rv.getVersion().getList(), rv.getRecord(), versionsInWhichTheRecordWasModified), 64)),
                column("Legislation", 128, rv -> rv.getVersion().getLegalBase()),
                column("First official reference", 128,
                        rv -> getFirstOfficialReference(rv.getVersion().getList(), rv.getRecord(), versionsInWhichTheRecordWasModified)),
                column("References history", 3900,
                        rv -> getFieldLimit(getOfficialReferenceHistory(rv.getVersion().getList(), rv.getRecord(), versionsInWhichTheRecordWasModified), 3900)),
                column("Category", 64, rv -> ""),
                column("Keywords", 1024, rv -> getFieldLimit(rv.getRecord().getKeywords(), 1024)),

                column(LAST_NAME, ColumnGroup.NAME,
                        rv -> getFieldLimit(FircosoftLastNameCompiler.getLastName(rv.getRecord()), 300)),
                column(FIRST_NAME, 300, rv -> getFieldLimit(getFirstName(rv.getRecord()).toUpperCase(), 300)),
                column(MIDDLE_NAME, 300, rv -> getFieldLimit(getMiddleName(rv.getRecord()).toUpperCase(), 300)),

                column("Street address", 300,
                        rv -> getFieldLimit(getFirstAddress(rv).map(RecordAndAddress::getAddress).map(this::getStreetAddress)
                                .orElse(""), 300)),
                column("City", 100,
                        rv -> getFieldLimit(getFirstAddress(rv).map(RecordAndAddress::getAddress).map(this::getCityAddress)
                                .orElse(""), 100)),
                column("State", 100,
                        rv -> getFieldLimit(getFirstAddress(rv).map(RecordAndAddress::getAddress).map(Address::getState).orElse(""), 100)),
                column("Country", 100, rv -> getFieldLimit(getRecordCountry(getFirstAddress(rv).map(RecordAndAddress::getAddress), rv.getRecord()), 100)),

                column("National identifiers", 128,
                        rv -> getFieldLimit(getIdentityDocuments(rv.getRecord())
                                .filter(id -> id.hasType(IDT_NATIONAL_ID))
                                .map(id -> id.getNumberOpt().orElse(""))
                                .collect(joining(" ")), 128)),
                column("Passport numbers", 128,
                        rv -> getFieldLimit(getIdentityDocuments(rv.getRecord()).filter(id -> id.hasType(IDT_PASSPORT))
                                .map(id -> id.getNumberOpt().orElse("")).collect(joining(" ")), 128)),
                column("BIC codes", 192, rv -> getFieldLimit(NullObjectUtils.getEntityRecordIfAny(rv.getRecord()).getBicCodes().stream().map(CodeBic::getCode)
                        .sorted().collect(joining(" ")), 192)),
                column("Other codes", 36, rv -> getFieldLimit(getOtherCodes(rv.getRecord()), 36)),
                column("Gender", 16, rv -> ExportFormatters.getPersonGender(rv.getRecord(), FileExportFormat.FIRCOSOFT)),
                column("Nationality", 128, rv -> getFieldLimit(extractNationalities(rv.getRecord()), 128)),
                column("Residence Country", 28, rv -> getFieldLimit(getResidenceCountry(rv.getRecord()), 28)),
                column("Date of birth", 128, rv -> getFieldLimit(extractDateOfBirth(rv.getRecord()), 128)),
                column("Place of birth", 128, rv -> getFieldLimit(extractPlaceOfBirth(rv.getRecord()), 128)),
                column("Date of death", 128,
                        rv -> getFieldLimit(ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getBiographyDatesOfType(rv.getRecord(), DATE_TYPE_DATE_OF_DEATH))
                                .collect(toTruncatedString(";", 128)), 128)),
                column("Occupation", 1024, rv -> getFieldLimit(getOccupation(rv.getRecord()), 1024)), column("User data", 64,
                        rv ->getFieldLimit("", 64)),
                column("Original ID", 64, rv -> getFieldLimit(rv.getRecord().getExternalReference(), 64)),
                column("Related IDs", 1024, rv -> getFieldLimit("", 1024)), column("Hyperlinks", 1024, urlFormatter::getRecordEnglishUrlWithLabel),
                column("Additional information", AdditionalInfoFormatter.ADDITIONAL_INFO_MAXIMUM_LENGTH,
                        rv -> getFieldLimit(AdditionalInfoFormatter.getAdditionalInformation(rv, 0, 7, FileExportFormat.FIRCOSOFT), 2048)),
                column("Hide IDs", 128, rv -> ""), column("Hide Origins", 128, rv -> ""),
                column("Hide in tags", 128, rv -> ""), column("Hide Units", 128, rv -> ""),
                column("Hide Senders/Receivers", 128, rv -> ""), column("Special link ID", 128, rv -> ""),
                column("Jurisdictions", 256, rv -> ""), column("Disabling Date", 10, rv -> ""));
    }

    public static String extractDateOfBirth(Record record) {
        return ExportFormatters.getBiographyDatesOfType(record, DATE_TYPE_DATE_OF_BIRTH)
                .collect(toTruncatedString(";", 128));
    }

    public static String extractPlaceOfBirth(Record record) {
        return ExportFormatters.getBirthPlaceCountryStreamForFircosoft(record).collect(toTruncatedString(";", 128));
    }

    private List<ColumnDefinition<RecordAndAlias>> createColumnsForAlt() {
        return asList(
                column(RECORD_NUMBER, 10, ra -> ra.getRecord().getRecordId()),
                column(QUALITY_HEADER, 1, ra -> ra.getAlias().getQualityOpt().map(this::isLowQualityAKA).orElse(false) ? "L" : "H"),
                column(LAST_NAME, ColumnGroup.NAME, this::getLastName),
                column(FIRST_NAME, ColumnGroup.NAME, this::getFirstName),
                column(MIDDLE_NAME, ColumnGroup.NAME, this::getMiddleName));
    }

    private boolean isLowQualityAKA(AliasQuality aliasQuality) {
        return aliasQuality.getBusinessConceptOpt().orElse(null) == ReferentialBusinessConcept.ALIAS_QUALITY_WEAK ||
                aliasQuality.getBusinessConceptOpt().orElse(null) == ReferentialBusinessConcept.ALIAS_QUALITY_WEAK_REC;
    }

    private List<ColumnDefinition<RecordAndCrypto>> createColumnsForCrypto() {
        return asList(
                column(RECORD_NUMBER, 10, rc -> rc.getRecord().getRecordId()),
                column(QUALITY_HEADER, 1, ra-> "H"),
                column(LAST_NAME, ColumnGroup.NAME, rc -> rc.getCrypto().getNumberOpt().orElse("")),
                column(FIRST_NAME, ColumnGroup.NAME, rc -> rc.getCrypto().getAdditionalInfo()),
                column(MIDDLE_NAME, ColumnGroup.NAME, ra-> ""));
    }

    private List<ColumnDefinition<RecordAndAddress>> createColumnsForAdd() {
        return asList(
                column("Main RecordID", 10, ra -> ra.getRecord().getRecordId()),
                column("Address ID", 10, ra -> ra.getAddress().getReglissReference()),
                column(QUALITY_HEADER, 1, ra -> "H"),
                column("Address", 300, ra -> getFieldLimit(Optional.of(ra.getAddress()).map(this::getStreetAddress).orElse(""), 300)),
                column("City", 100, ra -> getFieldLimit(Optional.of(ra.getAddress()).map(this::getCityAddress).orElse(""), 100)),
                column("State", 100, ra -> getFieldLimit(Optional.of(ra.getAddress()).map(Address::getState).orElse(""), 100)),
                column("Country", 100, ra -> getFieldLimit(getRecordCountry(Optional.of(ra.getAddress()), ra.getRecord()), 100)));
    }


    @Override
    public void writeHeader() {
        log.debug("Start generating fircosoft format {}.{}",
                fileWriter.getFileFormat().getFileFormat(),
                fileWriter.getFileFormat().getFileExtension());

        switch (fileWriter.getFileFormat().getFileExtension()) {
            case txt:
                writeHeaders(columnsForTxt, fileWriter);
                break;
            case alt:
                writeHeaders(columnsForAlt, fileWriter);
                break;
            case add:
                writeHeaders(columnsForAdd, fileWriter);
                break;
            default:
                throw new IllegalArgumentException();
        }
    }

    @Override
    public void writeElement(ExportPageType pageType, ExportElementData exportElementData, FileExportData fileExportData) {

        RegularExportElementData regularExportElementData = ((RegularExportElementData) exportElementData);
        Record recordToExport = regularExportElementData.getRecord();
        if (lastNameCanBeCompiled(recordToExport)) {
            switch (fileWriter.getFileFormat().getFileExtension()) {
                case txt:
                    writeDataForARecord(regularExportElementData, columnsForTxt);
                    break;
                case alt:
                    List<RecordAndAlias> recordAndAliases = makeRecordAndAlias(regularExportElementData).collect(toList());
                    writeDataForARecordAndChildren(recordAndAliases, columnsForAlt);
                    List<RecordAndCrypto> recordAndCrypto = makeRecordAndCrypto(regularExportElementData).collect(toList());
                    writeDataForARecordAndChildren(recordAndCrypto, columnsForCrypto);
                    break;
                case add:
                    List<RecordAndAddress> recordAndAddresses = getAddressesExceptFirst(regularExportElementData).filter(rv -> rv.getRecord().isNotCountryTypeRecord()).collect(toList());
                    writeDataForARecordAndChildren(recordAndAddresses, columnsForAdd);
                    break;
                default:
                    throw new IllegalArgumentException();
            }
        }
    }

    @Data
    private static class ColumnDefinition<T> {
        private final String headerLabel;
        private final int size;
        private final ColumnGroup columnGroup;
        private final Function<T, String> extractor;
    }

    private static <T> ColumnDefinition<T> column(String headerName, int size, Function<T, String> extractor) {
        return new ColumnDefinition<>(headerName, size, null, extractor);
    }

    private static <T> ColumnDefinition<T> column(String headerName, ColumnGroup columnGroup,
            Function<T, String> extractor) {
        return new ColumnDefinition<>(headerName, -1, columnGroup, extractor);
    }

    @Data
    public static class RecordAndAddress {
        private final Record record;
        private final Version version;
        private final Address address;
    }

    @Data
    public static class RecordAndAlias {
        private final Record record;
        private final Alias alias;
    }

    @Data
    public static class RecordAndCrypto {
        private final Record record;
        private final IdentityDocument crypto;
    }

    private Stream<RecordAndAlias> makeRecordAndAlias(RegularExportElementData recordVersion) {
        Record record = recordVersion.getRecord();
        return record.getAliases()
                .stream()
                .filter(alias-> lastNameCanBeCompiled(alias, record))
                .map(alias -> new RecordAndAlias(record, alias));
    }

    private boolean isValidDocumentNumber(String number) {
        if (number == null) {
            return false;
        }
        if (number.length() < 24) {
            return false;
        }
        Pattern badCharPattern = Pattern.compile(cryptoRegex);
        return !badCharPattern.matcher(number).find();
    }

    public Stream<RecordAndCrypto> makeRecordAndCrypto(RegularExportElementData recordVersion) {
        Record record = recordVersion.getRecord();
        if (record.getIdentityDocuments() == null) {
            return Stream.empty();
        }

        return record.getIdentityDocuments()
                .stream()
                .filter(Objects::nonNull)
                .filter(this::isCrypto)
                .map(this::normaliseCryptoDocument)
                .map(cryptoDoc -> {
                    String cleanNumber = extractCleanDocumentNumber(cryptoDoc);
                    cryptoDoc.setNumber(cleanNumber);
                    return new RecordAndCrypto(record, cryptoDoc);
                });
    }


    private boolean isCrypto(IdentityDocument id) {
        if (id == null) return false;
        String addInfo = safeTrim(id.getAdditionalInfo());
        String label  = (id.getType() != null) ? safeTrim(id.getType().getLabel()) : null;
        if (addInfo != null && addInfo.startsWith(PREFIX)) {
            return true;
        }
        if ("Digital Currency Address".equalsIgnoreCase(label)) {
            return true;
        }
        if (("Default".equalsIgnoreCase(label) || "Others".equalsIgnoreCase(label) )
                && addInfo != null && containsCryptoSymbol(addInfo)) {
            return true;
        }
        if (addInfo == null && ( "Default".equalsIgnoreCase(label) || "Others".equalsIgnoreCase(label) )) {
            String cleanNumber = extractCleanDocumentNumber(id);
            return isValidDocumentNumber(cleanNumber);

        }
        return false;
    }
    private boolean containsCryptoSymbol(String text) { return fircoIdNotes.stream().anyMatch(text::contains); }

    private static String safeTrim(String s) { return (s == null) ? null : s.trim(); }

    // TODO: [GAP - lines 333-334 not captured in screenshots]

    private IdentityDocument normaliseCryptoDocument(IdentityDocument id) {
        String addInfo = safeTrim(id.getAdditionalInfo());

        if (addInfo != null && addInfo.startsWith(PREFIX)) {
            return id;
        }

        if (addInfo != null)
        {
            id.setAdditionalInfo(PREFIX + id.getAdditionalInfo());
        }else{
            id.setAdditionalInfo(PREFIX);
        }
        return id;
    }


    private String extractCleanDocumentNumber(IdentityDocument doc) {
        String raw = doc.getNumberOpt()
                .map(Object::toString)
                .orElse("");
        return safeTrim(raw);
    }

    /**
     * @param ra
     * @return the last name
     */
    private String getLastName(RecordAndAlias ra) {
        if (ra.alias==null) {
            return "";
        } else {
            return getFieldLimit(FircosoftLastNameCompiler.getLastName(ra.alias,ra.getRecord()), 300);
        }
    }

    /**
     * @param ra
     * @return the first name
     */
    private String getFirstName(RecordAndAlias ra) {
        if(ra.alias==null||StringUtils.isEmpty(ra.alias.getFirstName())||ra.getRecord().getType() != RecordType.PERSON){
            return "";
        }else {
            if(StringUtils.isEmpty(ra.alias.getLastName())) {
                return "";
            }else {
                return getFieldLimit(ra.alias.getFirstName().toUpperCase(), 300);
            }

        }
    }

    /**
     *
     * @param ra
     * @return the middle name
     */
    private String getMiddleName(RecordAndAlias ra) {
        if(ra.alias==null||StringUtils.isEmpty(ra.alias.getMiddleName())||ra.getRecord().getType() != RecordType.PERSON) {
            return "";
        }else {
            return getFieldLimit(ra.alias.getMiddleName().toUpperCase(), 300);
        }
    }

    private <T> void writeDataForARecord(T record, List<ColumnDefinition<T>> columns) {
        EnumMap<ColumnGroup, MutableInt> columnGroups = createColumnGroups();
        writeData(record, columns, columnGroups);
    }

    private <T> void writeDataForARecordAndChildren(List<T> recordAndChildren, List<ColumnDefinition<T>> columns) {
        EnumMap<ColumnGroup, MutableInt> columnGroups = createColumnGroups();
        for (T recordAndChild : recordAndChildren) {
            writeData(recordAndChild, columns, columnGroups);
        }
    }

    private <T> void writeData(T element, List<ColumnDefinition<T>> columns, EnumMap<ColumnGroup, MutableInt> columnGroups) {
        initColumnGroups(columnGroups);
        for (ColumnDefinition<T> column : columns) {
            String raw = column.extractor.apply(element);
            if (raw != null) {
                raw = normalizeRow(raw, columnGroups, column);
            }
            fileWriter.addCell(raw);
        }
        fileWriter.writeLine();
    }


    private void initColumnGroups(EnumMap<ColumnGroup, MutableInt> columnGroups) {
        columnGroups.forEach((key, value) -> value.value = key.groupMaxLength);
    }


    private EnumMap<ColumnGroup, MutableInt> createColumnGroups() {
        EnumMap<ColumnGroup, MutableInt> columnGroups = new EnumMap<>(ColumnGroup.class);
        columnGroups.put(ColumnGroup.NAME, new MutableInt());
        return columnGroups;
    }

    /**
     *
     * @param raw the export fileWriter row to be normalised
     * @param columnGroups the groups that control max length over multiple columns
     * @param column
     * @return the string in wich the tab characters were replaced and string was truncated accorded to multiple column group maxLength
     */
    private <T> String normalizeRow(String raw, EnumMap<ColumnGroup, MutableInt> columnGroups,
            ColumnDefinition<T> column) {
        String result = raw.replaceAll("\t|\n|\r", " ").trim();

        int maxLength;
        if (column.getColumnGroup() != null && columnGroups.containsKey(column.getColumnGroup())) {
            MutableInt groupValue = columnGroups.get(column.getColumnGroup());
            maxLength = groupValue.value;
            groupValue.value = maxLength - Math.min(result.length(), maxLength);
        } else {
            maxLength = column.size;
        }
        return result.substring(0, min(maxLength, result.length()));
    }

    private <T> void writeHeaders(List<ColumnDefinition<T>> columns, GeneratedFileWriter file) {
        for (ColumnDefinition<?> column : columns) {
            file.addCell(column.getHeaderLabel());
        }
        file.writeLine();
    }

    private String getLastOfficialReference(ReglissList reglissList, Record record,
            Map<Long, Set<VersionNrStartDateVO>> versionsStartMap) {
        String listName50 = ExportFormatters.truncStr(reglissList.getName(), 50);
        return getFormattedAscendingOfficialReferences(record, versionsStartMap)
                .map(v -> formatOfficialReference(v, listName50)).findFirst().orElse("");

    }

    private String getFirstOfficialReference(ReglissList list, Record record,
            Map<Long, Set<VersionNrStartDateVO>> versionsStartMap) {
        String listName50 = ExportFormatters.truncStr(list.getName(), 50);
        return getFormattedDescendingOfficialReferences(record, versionsStartMap)
                .map(v -> formatOfficialReference(v, listName50)).findFirst().orElse("");
    }

    /**
     * @param list
     * @param record
     * @param versionsStartMap
     * @return the ordered reference history if any, excluding first and last
     */
    private String getOfficialReferenceHistory(ReglissList list, Record record,
            Map<Long, Set<VersionNrStartDateVO>> versionsStartMap) {
        List<String> history = getFormattedAscendingOfficialReferences(record, versionsStartMap).skip(1)
                .sorted(comparing(VersionNrStartDateVO::getVersionNumber)).skip(1)
                .map(v -> formatOfficialReference(v, list.getName())).collect(toList());
        Collections.reverse(history);
        return String.join(";", history);
    }

    private Stream<VersionNrStartDateVO> getFormattedDescendingOfficialReferences(Record record,
            Map<Long, Set<VersionNrStartDateVO>> versionsStartMap) {
        return versionsStartMap.get(record.getId()).stream().sorted(comparing(VersionNrStartDateVO::getVersionNumber));
    }

    private Stream<VersionNrStartDateVO> getFormattedAscendingOfficialReferences(Record record,
            Map<Long, Set<VersionNrStartDateVO>> versionsStartMap) {
        return versionsStartMap.get(record.getId()).stream()
                .sorted(comparing(VersionNrStartDateVO::getVersionNumber).reversed());
    }

    private String formatOfficialReference(VersionNrStartDateVO v, String listName) {
        String versionStartDate = ExportFormatters.formatDate(v.getStartDate(), "yyyyMMdd");
        return String.format("%s_%s_V%d", listName, versionStartDate, v.getVersionNumber());
    }

    private Stream<IdentityDocument> getIdentityDocuments(Record record) {
        return NullObjectUtils.getPersonRecordIfAny(record).getIdentityDocuments().stream();
    }

    private String getRecordTypeLetter(Record record) {
        switch (record.getType()) {
        case PERSON:
            return "I";
        case COUNTRY:
        case SEAPORT:
        case CITY:
        case AIRPORT:
        case OTHER:
            return "O";
        case ENTITY:
            return "C";
        case VESSEL:
            return "V";
        default:
            throw new IllegalArgumentException("" + record.getType());
        }
    }

    private String getDesignation(Record record) {

        String designation = "";

        int minProgram = record.getPrograms().stream()
                .filter(pr -> pr.hasOneOfTypes(DESIGNATION_TYPES))
                .filter(pr -> pr.getSanctionTypeOpt().isPresent())
                .mapToInt(pr -> DESIGNATION_TYPES.indexOf(pr.getSanctionType().getBusinessConcept()))
                .min()
                .orElse(100);

        int minIdentity = (int) record.getIdentityDocuments().stream()
                .filter(id -> id.hasOneOfTypes(DESIGNATION_TYPES))
                .filter(id -> id.getTypeOpt().isPresent())
                .mapToLong(id -> DESIGNATION_TYPES.indexOf(id.getType().getBusinessConcept()))
                .min()
                .orElse(100);


        if(minProgram < minIdentity) {
            designation = record.getPrograms().stream()
                    .filter(pr -> pr.getSanctionTypeOpt().isPresent())
                    .filter(pr -> DESIGNATION_TYPES.get(minProgram).equals(pr.getSanctionTypeOpt().get().getBusinessConcept()))
                    .map(this::getProgramLabelOrReference)
                    .sorted()
                    .collect(joining(";"));
        }

        if(minIdentity < minProgram){
            designation = record.getIdentityDocuments().stream()
                    .filter(id -> id.getTypeOpt().isPresent())
                    .filter(id -> DESIGNATION_TYPES.get(minIdentity).equals(id.getTypeOpt().get().getBusinessConcept()))
                    .map(this::getIdentityLabelOrReference)
                    .sorted()
                    .collect(joining(";"));
        }

        return StringUtils.isEmpty(designation) ? "UNKNOWN" : designation;
    }

    private String getProgramLabelOrReference(Program pr) {
        String designation;

        switch(pr.getSanctionType().getBusinessConcept()) {

            case PROGRAM_TYPE_OFAC_PROGRAM_ID :
            case PROGRAM_TYPE_EU_SANCTIONS_PROGRAME_INDICATOR:
                designation =  pr.getLabelOpt().orElse("");
                break;

            case PROGRAM_TYPE_UN_PERMANENT_REFERENCE_NO:
                designation = pr.getRefferenceGroupOpt().orElse("");
                break;

            default:
                designation = "";
        }

        return designation;
    }

    private String getIdentityLabelOrReference(IdentityDocument id) {
        if(id.getType().getBusinessConcept() == IDT_INTERNATIONAL_MARITIME_ORGANISATION_SHIP_NO) {
            return id.getRefferenceGroupOpt().orElse("");
        }
        return "";
    }

    private String getFirstName(Record record) {
        if (record.getType() == RecordType.PERSON) {
            PersonRecord person = (PersonRecord) record;
            return defaultString(person.getFirstName());
        }
        return "";
    }

    private String getMiddleName(Record record) {
        if (record.getType() == RecordType.PERSON) {
            PersonRecord person = (PersonRecord) record;
            return defaultString(person.getMiddleName());
        }
        return "";
    }

    private String getRecordCountry(Optional<Address> addressOpt, Record record) {
            if(record.getType() == RecordType.COUNTRY) {
                return record.getName();
            }
            if (!addressOpt.isPresent()) {
                return "";
            } else {
                Address address = addressOpt.get();
                String defaultValue = "";
                if (isNotEmpty(address.getAddress()) || isNotEmpty(address.getZipCode())
                        || isNotEmpty(address.getState()) || isNotEmpty(address.getCity())) {
                    defaultValue = "unknown";
                }
                return address.getCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).orElse(defaultValue);
            }
        }

        private String getStreetAddress(Address address) {
            return (defaultString(address.getAddress(), "") + " " + defaultString(address.getZipCode(), "")).replace(",", "");
        }

        private String getCityAddress(Address address) {
            if (isNotBlank(address.getCity())) {
                return address.getCity();
            }
            if (address.getAddress() != null || address.getZipCode() != null) {
                return "unknown";
            } else {
                return "";
            }
        }

        /**
         *
         * @param record
         * @return ISIN codes for entity, IMO for vessel
         */
        private String getOtherCodes(Record record) {
            switch (record.getType()) {
            case ENTITY:
                EntityRecord entity = (EntityRecord) record;
                List<String> entityCodes = entity.getIsinCodes().stream()
                    .map(CodeIsin::getCode).collect(toList());
                return String.join(" ", entityCodes);
            case VESSEL:
                VesselRecord vessel = (VesselRecord) record;
                String code = defaultString(vessel.getImo());
                return code.length() == 7 ? code : "";
            default:
                return "";
            }
        }

        public static String extractNationalities(Record record) {
            return ExportFormatters.getCountryStream(NullObjectUtils.getPersonRecordIfAny(record), ReferentialBusinessConcept.COUNTRY_TYPE_CITIZENSHIP)
                    .collect(joining(";"));
        }

        private String getResidenceCountry(Record record) {
            return ExportFormatters.getResidenceStream(record).collect(joining(";"));
        }

        private String getOccupation(Record record) {
            return NullObjectUtils.getPersonRecordIfAny(record).getPersonFunctions().stream()
                    .map(PersonFunction::getFunctionName).filter(StringUtils::isNotEmpty).collect(joining(","));
        }

        private Optional<RecordAndAddress> getFirstAddress(RegularExportElementData rv) {
            return makeRecordAndAddress(rv).min(comparing(ra -> ra.getAddress().getReglissReference(), Comparator.nullsLast(Comparator.naturalOrder())));
        }

        private Stream<RecordAndAddress> getAddressesExceptFirst(RegularExportElementData rv) {
            Optional<RecordAndAddress> firstAddress = getFirstAddress(rv);
            return firstAddress
                    .map(recordAndAddress -> rv.getRecord().getAddresses().stream()
                            .filter(adr -> !adr.equals(recordAndAddress.getAddress()))
                            .map(a -> new RecordAndAddress(rv.getRecord(), rv.getVersion(), a)))
                    .orElseGet(Stream::empty);
        }

        private Stream<RecordAndAddress> makeRecordAndAddress(RegularExportElementData rv) {
            Record record = rv.getRecord();
            if (record instanceof AddressContainer) {
                return ((AddressContainer) record).getAddresses().stream()
                        .map(a -> new RecordAndAddress(record, rv.getVersion(), a));
            } else {
                return Stream.empty();
            }
        }

        public static String getFieldLimit(String inputData, int maxBytes) {
            if (StringUtils.isEmpty(inputData)) {
                return inputData;
            }
            while((inputData.length() / 2) > maxBytes){
                inputData = inputData.substring(0, inputData.length() / 2);
            }
            int byteLength = inputData.getBytes(StandardCharsets.UTF_8).length;
            if (byteLength > maxBytes) {
                for (int i = 1, len = inputData.length(); i<= len; i++ ) {
                    if ((inputData.substring(0, (len - i)).getBytes(StandardCharsets.UTF_8).length <= maxBytes) {
                        return inputData.substring(0, len - i);
                    }
                }
            }
            return inputData;
        }
}
