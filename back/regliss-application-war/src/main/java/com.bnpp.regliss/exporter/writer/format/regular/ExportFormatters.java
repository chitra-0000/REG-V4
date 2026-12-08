package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.entity.ReglissListType;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.ReferentialBusinessConcept;
import com.bnpp.regliss.entity.referential.record.*;
import com.bnpp.regliss.utils.NullObjectUtils;
import org.apache.commons.lang.StringUtils;
// TODO: [ILLEGIBLE - verify this import] import for Optionals.toStream was not visible in any captured screenshot of this file's import block
import org.springframework.data.util.Optionals;

import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.bnpp.regliss.entity.referential.ReferentialBusinessConcept.ALIAS_TYPE_RECLASSIFIED_AKA;
import static java.util.Comparator.comparing;
import static java.util.stream.Collectors.joining;

public class ExportFormatters {
    private ExportFormatters() { throw new IllegalStateException("Only static method class"); }

    public static final String SPACE_DELIMITER = " ";
    public static final String VESSEL_DELIMITER = ";";
    public static final String VESSEL_DELIMITER_REPLACEMENT = ", ";
    public static final String POB_DELIMITER = "/";
    public static final String DATE_FORMAT = "dd/MM/yyyy";
    public static final int SPACE_AND_COMMO_LENGTH = 2;
    public static final int FIRCO_FIELD_LIMIT_POB = 128;

    public static String getSanctionType(ReglissListType sanctionType) {
        switch (sanctionType) {
            case DERIVATIVE:
                return "E";
            case REGULATORY:
                return "T";
            case INTERNAL_POLICY:
                return "T";
            default:
                throw new IllegalArgumentException(
                        "No such value for enum pf class " + ReglissListType.class + " : " + sanctionType);
        }
    }

    public static Stream<String> getCleanedDatesFormatStream(Stream<String> dates) {
        return dates.map(ExportFormatters::getCleanDate);
    }

    public static String getCleanDate(String date){
        if (date==null){
            return "";
        }
        return date.replaceAll("[/|-]", "");
    }

    public static Stream<String> getBirthDatesWithAdditionlInfoStream(Record record) {
        return NullObjectUtils.getPersonRecordIfAny(record)
                .getBiographies().stream()
                .sorted(comparing(PersonBiography::getId))
                .filter(bio -> bio.getDateValueStrOpt().isPresent())
                .map(bio -> joinStrings(bio.getDateValueStrOpt().get(),
                        bio.getAdditionalInfo()));
    }

    public static Stream<String> getBiographyDatesOfType(Record record, ReferentialBusinessConcept businessConcept) {
        return NullObjectUtils.getPersonRecordIfAny(record)
                .getBiographies().stream()
                .filter( pb -> pb.hasDateType(businessConcept))
                .sorted(comparing(PersonBiography::getId))
                .map(PersonBiography::getDateValueStrOpt)
                .filter(Optional::isPresent)
                .map(Optional::get);
    }

    public static Stream<String> getDateDetail(Record record, ReferentialBusinessConcept dateType) {
        return record.getDatesDetails().stream().filter(dd -> dd.hasType(dateType))
                .map(DateDetails::getDateValueStr);
    }

    public static Stream<String> getNationalitiesStream(Record record, int limit) {
        return getCountryStream(record, ReferentialBusinessConcept.COUNTRY_TYPE_CITIZENSHIP,
                ReferentialBusinessConcept.COUNTRY_TYPE_AFFILIATION, ReferentialBusinessConcept.COUNTRY_TYPE_REGISTRATION).limit(limit);
    }

    public static Stream<String> getCitizenshipStream(Record record, int limit) {
        return getCountryStream(NullObjectUtils.getPersonRecordIfAny(record), ReferentialBusinessConcept.COUNTRY_TYPE_CITIZENSHIP)
                .limit(limit);
    }

    public static Stream<String> getResidenceStream(Record record) {
        return getCountryStream(record, ReferentialBusinessConcept.COUNTRY_TYPE_RESIDENCE);
    }

    public static Stream<String> getCountryStream(Record record, ReferentialBusinessConcept... countryTypes) {
        return record.getCountriesDetails().stream().filter(n -> countryDetailIsOfType(n, countryTypes))
                .sorted(comparing(CountryDetails::getId)).map(CountryDetails::getCountryOpt).filter(Optional::isPresent)
                .map(Optional::get).map(RecordReferential::getLabel);
    }

    private static boolean countryDetailIsOfType(CountryDetails n, ReferentialBusinessConcept[] countryTypes) {
        Optional<CountryType> type = n.getTypeOpt();
        return type.filter(
                countryType -> Stream.of(countryTypes).anyMatch(countryType::hasBusinessConcept)
        ).isPresent();
    }

    public static Stream<String> getPrograms(Record record, int limit) {
        return record.getPrograms().stream().sorted(comparing(Program::getId)).limit(limit)
                .map(pr -> pr.getLabelOpt().orElse(""));
    }
    public static Stream<String> getProgramsForGenericExport(Record record) {
        return Arrays.stream(new String[]{record.getKeywords()});
    }
    public static String truncStr(String str, int len) {
        if (str != null && str.length() > len)
            str = str.substring(0, len);

        return str;
    }

    public static String joinStrings(String... strings) {
        return Stream.of(strings)
                .filter(StringUtils::isNotEmpty)
                .collect(joining(SPACE_DELIMITER));
    }

    public static String toUpperCase(String anyCase) {
        if (StringUtils.isNotEmpty(anyCase)) {
            return anyCase.toUpperCase();
        }
        return anyCase;
    }

    public static String formatDate(LocalDate date, String pattern) {
        try {
            return date.format(DateTimeFormatter.ofPattern(pattern));
        } catch (Exception e) {
            return null;
        }
    }

    public static String formatDate(String dateStr, String pattern) {
        try {
            Pattern p = Pattern.compile(pattern);
            Matcher m = p.matcher(dateStr);
            if (!m.matches()) {
                return dateStr;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public static String formatDateToSpecificPattern(String dateStr) {
        DateFormat patternDateInvalid = new SimpleDateFormat("yyyy-MM-dd");
        DateFormat patternDateValid = new SimpleDateFormat(DATE_FORMAT);

        try {
            Date date = patternDateInvalid.parse(dateStr);
            return patternDateValid.format(date);
        } catch (ParseException e) {
            return dateStr;
        }

    }

    public static Stream<String> getBirthPlaceCountryStream(Record record) {
        return NullObjectUtils.getPersonRecordIfAny(record)
                .getBiographies().stream()
                .sorted(comparing(PersonBiography::getId))
                .map(ExportFormatters::getBirthPlaceAndCountryNameElement)
                .filter(s -> !s.isEmpty());
    }

    public static String getPersonGender(Record record, FileExportFormat format) {
        Set<Gender> genders = NullObjectUtils.getPersonRecordIfAny(record).getGenders();
        if (genders.size() != 1) {
            return "";
        }

        return mapToGenderString(genders.iterator().next(), format);
    }

    public static Optional<String> getLastNameOrIsinCondition(Version version, Record record, List<String> listOfIsinCodeReplaceName) {
        if (record.getType() == RecordType.ENTITY && !listOfIsinCodeReplaceName.isEmpty() &&
                listOfIsinCodeReplaceName.contains(version.getList().getReference())) {
            return Optional.of(NullObjectUtils.getEntityRecordIfAny(record).getIsinCodes().stream().map(CodeIsin::getCode).findFirst().orElse(""));
        }
        return Optional.empty();
    }

    public static String mapToGenderString(Gender gender, FileExportFormat format) {
        if (gender.hasBusinessConcept(ReferentialBusinessConcept.GENDER_MALE)) {
            return "M";
        }
        if (gender.hasBusinessConcept(ReferentialBusinessConcept.GENDER_FEMALE)) {
            return "F";
        }
        if (gender.hasBusinessConcept(ReferentialBusinessConcept.GENDER_UNKNOWN)) {
            if (format == FileExportFormat.FIRCOSOFT) {
                return "";
            } else {
                return "Unknown";
            }
        }
        return "";
    }


    private static String getBirthPlaceAndCountryNameElement(PersonBiography personBiography) {
        List<Optional<String>> strings = Arrays.asList(personBiography.getBirthPlaceOpt(),
                personBiography.getBirthCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault));

        return strings.stream()
                .flatMap(Optionals::toStream)
                .map(s -> s.replace(",", ""))
                .filter(StringUtils::isNotEmpty)
                .collect(Collectors.joining(", "));
    }


    static String getReferentialLabelUnknownForDefault(RecordReferential ref){
        return ReferentialBusinessConcept.DEFAULT_VALUE==ref.getBusinessConcept()?"unknown":ref.getLabel();
    }


    static String mapAliasType(AliasType aliasType){
        if(ALIAS_TYPE_RECLASSIFIED_AKA.equals(aliasType.getBusinessConcept())){
            return "Also Known As";
        }
        return aliasType.getLabel();
    }

    public static LocalDate getFormatedDateForExport(String date) {
        LocalDate dateFormated=null;
        List<DateTimeFormatter> wrongFormatters = Arrays.asList(
                DateTimeFormatter.ofPattern("yyyy-MM-dd"),
                DateTimeFormatter.ofPattern("yyyy-MMM-dd"),
                DateTimeFormatter.ofPattern(DATE_FORMAT),
                DateTimeFormatter.ofPattern("dd-MMM-yy"),
                DateTimeFormatter.ofPattern("dd-MMM-yyyy"),
                DateTimeFormatter.ofPattern("dd.MM.yyyy"),
                DateTimeFormatter.ofPattern("dd-MM-yyyy"));
        for (DateTimeFormatter formatter : wrongFormatters) {
            try {
                dateFormated = LocalDate.parse(date, formatter);

                break;
            } catch (DateTimeParseException e1) {

            }
        }
        return dateFormated;
    }

    public static Stream<String> getBirthPlaceCountryStreamForFircosoft(Record record) {
        return NullObjectUtils.getPersonRecordIfAny(record)
                .getBiographies().stream()
                .sorted(comparing(PersonBiography::getId))
                .map(ExportFormatters::getBirthPlaceAndCountryNameElementForFircosoft)
                .filter(s -> !s.isEmpty());
    }

    private static String getBirthPlaceAndCountryNameElementForFircosoft(PersonBiography personBiography) {
        int limitSize = 0;
        String placeName = "";
        String countryName= "";
        int placeLength = 0;
        int countryLength = 0;

        if (personBiography.getBirthPlaceOpt().isPresent()) {
            placeLength = (personBiography.getBirthPlaceOpt().get().getBytes(StandardCharsets.UTF_8).length);
            placeName = personBiography.getBirthPlaceOpt().get();
        }

        if (personBiography.getBirthCountryOpt().isPresent()) {
            countryLength = personBiography.getBirthCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).get().getBytes(StandardCharsets.UTF_8).length;
            countryName = personBiography.getBirthCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).get();
        }

        if (placeLength != 0 && countryLength != 0 && (placeLength + countryLength + SPACE_AND_COMMO_LENGTH > FIRCO_FIELD_LIMIT_POB)) {
            limitSize = personBiography.getBirthPlaceOpt().get().length() - (countryLength + SPACE_AND_COMMO_LENGTH);
            placeName = personBiography.getBirthPlaceOpt().get().substring(0, limitSize);
        }

        else if (placeLength > FIRCO_FIELD_LIMIT_POB && countryLength == 0) {
            placeName = FircosoftExportFormatWriter.getFieldLimit(placeName, FIRCO_FIELD_LIMIT_POB);
        }

        else if (countryLength > FIRCO_FIELD_LIMIT_POB && placeLength == 0) {
            countryName = FircosoftExportFormatWriter.getFieldLimit(countryName, FIRCO_FIELD_LIMIT_POB);
        }


        List<String> strings = Arrays.asList(placeName,countryName);
        return strings.stream()
                .map(s -> s.replace(",", ""))
                .filter(StringUtils::isNotEmpty)
                .collect(Collectors.joining(", "));
    }
}
