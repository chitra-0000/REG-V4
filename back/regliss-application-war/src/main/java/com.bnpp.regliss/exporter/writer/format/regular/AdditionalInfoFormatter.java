package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.entity.ImportFileType;
import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.*;
import com.bnpp.regliss.entity.referential.FileExportFormat;
import com.bnpp.regliss.entity.referential.ReferentialBusinessConcept;
import com.bnpp.regliss.entity.referential.record.ProgramSanctionType;
import com.bnpp.regliss.utils.FormatDateUtil;
import com.bnpp.regliss.utils.NullObjectUtils;
import org.apache.commons.lang.StringUtils;

import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.bnpp.regliss.entity.referential.ReferentialBusinessConcept.*;
import static com.bnpp.regliss.exporter.writer.format.regular.StringTruncateCollector.toTruncatedString;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toList;
import static org.apache.commons.lang.StringUtils.isNotBlank;

public class AdditionalInfoFormatter {
    private AdditionalInfoFormatter() { throw new IllegalStateException("Static methods class only"); }
    private static final List<ReferentialBusinessConcept> PERSON_ID_DOC_ORDER = Stream.of(IDT_SOCIAL_SECURITY_NO,
            IDT_DRIVING_LICENCE_NO,
            IDT_NATIONAL_CRIMINAL_IDENTIFICATION_CODE,
            IDT_NATIONAL_TAX_NUMBER,
            IDT_OTHERS,
            IDT_DUNS_NUMBER,
            IDT_NPI,
            IDT_FEDERAL_BUREAU_OF_PRISON_REGISTER_NUMBER,
            IDT_AIRCRAFT_MANUFACTURER_SN,
            IDT_AIRCRAFT_CONSTRUCTION_LF_SN,
            IDT_LEGAL_ENTITY_IDENTIFIER,
            IDT_STANDARD_INDUSTRIAL_CLASSIFICATION,
            IDT_NAICS,
            IDT_NACE,
            IDT_ISIN,
            IDT_OSFI_NORTH_KOREA_ID,
            IDT_CENTRAL_REGISTRATION_DEPOSITORY).collect(Collectors.toList());
    private static final List<ReferentialBusinessConcept> VESSEL_ENTITY_ID_DOC_ORDER = Stream.of(
            IDT_COMPANY_IDENTIFICATION_NO,
            IDT_NATIONAL_TAX_NUMBER,
            IDT_OTHERS,
            IDT_DUNS_NUMBER,
            IDT_NPI,
            IDT_FEDERAL_BUREAU_OF_PRISON_REGISTER_NUMBER,
            IDT_AIRCRAFT_MANUFACTURER_SN,
            IDT_AIRCRAFT_CONSTRUCTION_LF_SN,
            IDT_LEGAL_ENTITY_IDENTIFIER,
            IDT_STANDARD_INDUSTRIAL_CLASSIFICATION,
            IDT_NAICS,
            IDT_NACE,
            IDT_ISIN,
            IDT_OSFI_NORTH_KOREA_ID,
            IDT_CENTRAL_REGISTRATION_DEPOSITORY).collect(Collectors.toList());

    private static final List<ReferentialBusinessConcept> IDENTITY_PROGRAM_TYPES = Stream.of(
            PROGRAM_TYPE_OFAC_PROGRAM_ID,
            PROGRAM_TYPE_EU_SANCTIONS_PROGRAME_INDICATOR,
            PROGRAM_TYPE_OFAC_ADDITIONAL_SANCTIONS_INFORMATION).collect(toList());

    public static final int ADDITIONAL_INFO_MAXIMUM_LENGTH = 8192;
    private static final String PARTY_S_ID_S = " Party's ID's:";
    private static final String DATE_HEADER_LABEL = " DateEnreg:";

    /**
     * Aditional information field has same content for all formats.
     *
     * @return filed content
     */
    public static String getAdditionalInformation(RegularExportElementData rv, int skipBiographies, int skipAddresses, FileExportFormat format) {
        Record rec = rv.getRecord();
        Version version = rv.getVersion();
        LimitedStringBuilder info = new LimitedStringBuilder(ADDITIONAL_INFO_MAXIMUM_LENGTH);
        addAddInfoSection(info, "RefVigilance:", rec.getReglissReference());
        addAddInfoSection(info, " Sanction:", ExportFormatters.getSanctionType(rv.getVersion().getList().getType()));
        addAddInfoSection(info, " V:", version.getVersionNumber().toString());
        addAddInfoSection(info, " DateOff:", ExportFormatters.formatDate(version.getStartDate(), ExportFormatters.DATE_FORMAT));
        if(format.equals(FileExportFormat.FIRCOSOFT) && (version.getImportFileType().name().equals(ImportFileType.DOW_JONES_WATCHLIST.name())
                ||
                version.getImportFileType().name().equals(ImportFileType.DOW_JONES_CORE.name())
                ||
                version.getImportFileType().name().equals(ImportFileType.DOW_JONES_AME.name())
        )) {
            addInfoSectionWhenSacReferenceIsNotEmpty(rec, info);
        } else {
            addAddInfoSection(info, DATE_HEADER_LABEL, rec.getStartDateStr());
        }

        if (rec instanceof PersonRecord) {
            PersonRecord person = (PersonRecord) rec;
            getPersonAdditionalInfo(info, person, skipBiographies, skipAddresses, format);
            addAddInfoSection(info, PARTY_S_ID_S, getIdentityDocsStream(person, PERSON_ID_DOC_ORDER));
        } else if (rec instanceof EntityRecord) {
            EntityRecord entity = (EntityRecord) rec;
            addAddInfoSection(info, "", getExtraAddressStream(entity, skipAddresses));
            addAddInfoSection(info, PARTY_S_ID_S, getIdentityDocsStream(entity, VESSEL_ENTITY_ID_DOC_ORDER));
            getEntityAdditionalInfo(info, entity);
        } else {
            addAddInfoSection(info, "", getExtraAddressStream(rec, skipAddresses));
        }
        if (rec instanceof VesselRecord) {
            VesselRecord vessel = (VesselRecord) rec;
            addAddInfoSection(info, PARTY_S_ID_S, getIdentityDocsStream(vessel, VESSEL_ENTITY_ID_DOC_ORDER));
            getVesselAdditionalInfo(info, vessel);
        }

        addAddInfoSection(info, " ",
                rec.getPrograms().stream()
                        .filter(pr -> (pr.getSanctionTypeOpt().isPresent()
                                && StringUtils.isNotEmpty(pr.getSanctionTypeOpt().get().getLabel()))
                                || StringUtils.isNotEmpty(pr.getLabelOpt().orElse(null))
                                || StringUtils.isNotEmpty(pr.getDescription()))
                        .filter(pr -> pr.hasOneOfTypes(IDENTITY_PROGRAM_TYPES))
                        .map(pr -> pr.getSanctionTypeOpt().map(ProgramSanctionType::getLabel).orElse("") + ":"
                                + pr.getLabelOpt().orElse("")
                                + (StringUtils.isEmpty(pr.getDescription()) ? "" : " " + pr.getDescription()))
                        .sorted().collect(toTruncatedString(",", ADDITIONAL_INFO_MAXIMUM_LENGTH - info.length())));
        if (rec instanceof VesselRecord) {
            VesselRecord vessel = (VesselRecord) rec;
            getVesselCallSign(info, vessel);
        }

        addAddInfoSection(info, " InfoComp:", rec.getAdditionalInfo());
        addAddInfoSection(info, " Rem:", rec.getComments());
        if(format.equals(FileExportFormat.FIRCOSOFT)) {
            addAddInfoSection(info, " LastMod:", rec.getSynthesisModDate());
            addAddInfoSection(info, " Instr:", rec.getInstruction());
        }

        return info.toString();
    }

    private static void addInfoSectionWhenSacReferenceIsNotEmpty(Record rec, LimitedStringBuilder info) {
        if (!rec.getSanctionReferences().isEmpty()) {
            Set<LocalDate> sanctionSinceDate=rec.getSanctionReferences().stream().filter(sr -> ExportFormatters.getFormatedDateForExport(sr.getSinceDateStr())!=null)
                    .map(sr -> ExportFormatters.getFormatedDateForExport(sr.getSinceDateStr())).collect(Collectors.toSet());
            if(!StringUtils.isEmpty(rec.getStartDateStr()) && ExportFormatters.getFormatedDateForExport(rec.getStartDateStr())!=null) {
                sanctionSinceDate.add(ExportFormatters.getFormatedDateForExport(rec.getStartDateStr()));
            }
            Optional<LocalDate> date = sanctionSinceDate.stream().min(Comparator.comparing(LocalDate::toEpochDay));
            String sanctionDate = "";
            if (date.isPresent()) {
                sanctionDate = date.get().toString();
            }
            addAddInfoSection(info, DATE_HEADER_LABEL, ExportFormatters.formatDateToSpecificPattern(sanctionDate));
        } else {
            addAddInfoSection(info, DATE_HEADER_LABEL, rec.getStartDateStr());
        }
    }

    private static void getPersonAdditionalInfo(LimitedStringBuilder info, PersonRecord person,
            int skipBiographies, int skipAddresses, FileExportFormat format) {

        addAddInfoSection(info, " DOB:",
                ExportFormatters.getCleanedDatesFormatStream(getExtraBirthDatesStream(person, skipBiographies)));
        addAddInfoSection(info, " POB:", getExtraBirthPlaceCountryStream(person, skipBiographies));
        addAddInfoSection(info, "", getExtraAddressStream(person, skipAddresses));
        addAddInfoSection(info, " DeathDate:", ExportFormatters.getCleanedDatesFormatStream(ExportFormatters.getBiographyDatesOfType(person, DATE_TYPE_DATE_OF_DEATH)));
        addAddInfoSection(info, " Gender:", ExportFormatters.getPersonGender(person, format));
    }

    private static void getEntityAdditionalInfo(LimitedStringBuilder info, EntityRecord entity) {
        addAddInfoSection(info, " AffiliationCountry:", ExportFormatters.getCountryStream(entity, ReferentialBusinessConcept.COUNTRY_TYPE_AFFILIATION));
        addAddInfoSection(info, " RegistrationCountry:", ExportFormatters.getCountryStream(entity, ReferentialBusinessConcept.COUNTRY_TYPE_REGISTRATION));
        addAddInfoSection(info, " BIC:",
                NullObjectUtils.getEntityRecordIfAny(entity).getBicCodes().stream().map(CodeBic::getCode));
        addAddInfoSection(info, " RegistrationDate:", ExportFormatters.getDateDetail(entity, ReferentialBusinessConcept.DATE_TYPE_DATE_OF_REGISTRATION));
        addAddInfoSection(info, " CessationDate:", ExportFormatters.getDateDetail(entity, ReferentialBusinessConcept.DATE_TYPE_DATE_OF_CESSATION));
    }

    private static void getVesselAdditionalInfo(LimitedStringBuilder info, VesselRecord vessel) {
        addAddInfoSection(info, " AffiliationCountry:", ExportFormatters.getCountryStream(vessel, ReferentialBusinessConcept.COUNTRY_TYPE_AFFILIATION));
        addAddInfoSection(info, " RegistrationCountry:", ExportFormatters.getCountryStream(vessel, ReferentialBusinessConcept.COUNTRY_TYPE_REGISTRATION));
        addAddInfoSection(info, " IMO:", vessel.getImo());
        if (null != vessel.getVesselType()) {
            Arrays.stream(vessel.getVesselType().split(ExportFormatters.VESSEL_DELIMITER))
                    .forEach(e -> addAddInfoSection(info, " VesselType:", e + ","));
            info.removeLastChar();
        }
        if (null != vessel.getTonnage()) {
            Arrays.stream(vessel.getTonnage().split(ExportFormatters.VESSEL_DELIMITER))
                    .forEach(e -> addAddInfoSection(info, " Tonnage:", e + ","));
            info.removeLastChar();
        }
        if (null != vessel.getGrossTonnage()) {
            Arrays.stream(vessel.getGrossTonnage().split(ExportFormatters.VESSEL_DELIMITER))
                    .forEach(e -> addAddInfoSection(info, " GrossTonnage:", e + ","));
            info.removeLastChar();
        }
        if (null != vessel.getOwner()) {
            Arrays.stream(vessel.getOwner().split(ExportFormatters.VESSEL_DELIMITER))
                    .forEach(e -> addAddInfoSection(info, " Owner:", e + ","));
            info.removeLastChar();
        }
        if (null != vessel.getFlag()) {
            Arrays.stream(vessel.getFlag().split(ExportFormatters.VESSEL_DELIMITER))
                    .forEach(e -> addAddInfoSection(info, " Flag:", e + ","));
            info.removeLastChar();
        }
    }

    private static void getVesselCallSign(LimitedStringBuilder info, VesselRecord vessel) {
        if (null != vessel.getCallSign()) {
            Arrays.stream(vessel.getCallSign().split(ExportFormatters.VESSEL_DELIMITER))
                    .forEach(e -> addAddInfoSection(info, " Call Sign:", e + ","));
            info.removeLastChar();
        }
    }

    private static Stream<String> getExtraBirthPlaceCountryStream(Record rec, int skipped) {
        return ExportFormatters.getBirthPlaceCountryStream(rec).skip(skipped);
    }

    private static void addAddInfoSection(LimitedStringBuilder info, String header, String value) {
        if (isNotBlank(value)) {
            info.append(header).append(value);
        }
    }

    private static void addAddInfoSection(LimitedStringBuilder info, String header, Stream<String> content) {
        String value = content
                .collect(toTruncatedString(",", ADDITIONAL_INFO_MAXIMUM_LENGTH - info.length() - header.length()));
        if (isNotBlank(value)) {
            info.append(header).append(value);
        }
    }

    private static String getExtraAddressStream(Record rec, int skipped) {
        String extraAddresses = "";
        if (rec instanceof AddressContainer) {
            AddressContainer addressContainer = (AddressContainer) rec;

            extraAddresses = addressContainer.getAddresses().stream().sorted(Comparator.comparing(Address::getId))
                    .skip(skipped)
                    .map(e -> " Addl. address:" + mapAddressElement(e.getAddress()) + ", "
                            + mapAddressElement(e.getCity()) + ", " + mapAddressElement(e.getZipCode()) + ", " + mapAddressElement(e.getState()) + ", "
                            + e.getCountryOpt().map(ExportFormatters::getReferentialLabelUnknownForDefault).orElse(""))
                    .collect(joining(" "));
        }

        return extraAddresses;
    }

    private static String mapAddressElement(String value) { return value == null ? "" : value; }

    public static Stream<String> getIdentityDocsStream(Record rec, List<ReferentialBusinessConcept> idDocOrder) {
        return rec.getIdentityDocuments().stream()
                .filter(doc -> doc.getType() != null)
                .filter(doc -> idDocOrder.contains(doc.getType().getBusinessConceptOpt().orElse(null)))
                .sorted(Comparator.comparing(getTypeComparisonFunction(idDocOrder)).thenComparing(IdentityDocument::getId))
                .map(t -> ExportFormatters.joinStrings(t.getType().getLabel(), t.getNumberOpt().orElse(""),
                        t.getCountryOpt().map(c -> "(" + c.getLabel() + ")").orElse(""), t.getAdditionalInfo()))
                .filter(StringUtils::isNotEmpty);
    }

    private static Function<IdentityDocument, Integer> getTypeComparisonFunction(List<ReferentialBusinessConcept> idDocOrder) {
        return t -> idDocOrder.indexOf(t.getType().getBusinessConceptOpt().orElse(null));
    }

    public static Stream<String> getExtraBirthDatesStream(Record rec, int skipped) {
        return ExportFormatters.getBiographyDatesOfType(rec, DATE_TYPE_DATE_OF_BIRTH).skip(skipped);
    }
}
