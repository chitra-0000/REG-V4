package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.entity.record.Alias;
import com.bnpp.regliss.entity.record.PersonRecord;
import com.bnpp.regliss.entity.record.Record;
import com.bnpp.regliss.entity.referential.record.RecordType;
import org.apache.commons.lang.StringUtils;

import java.util.stream.Stream;

import static java.util.stream.Collectors.joining;

public class FircosoftLastNameCompiler {
    private FircosoftLastNameCompiler() { throw new IllegalStateException("Static methods class only"); }

    /**
     *
     * @param record
     * @return last name for individuals or concatenation of other names if present
     *         or else fullname , full name for other types
     */
    public static String getLastName(Record record) {
        String lastName;
        if (record.getType() == RecordType.PERSON) {
            PersonRecord person = (PersonRecord) record;
            lastName = compilePersonLastName( person.getFirstName(), person.getMiddleName(), person.getLastName(),
                    person.getName(), person.getSuffix());
        } else if(record.getType() == RecordType.COUNTRY){
            lastName = "*";
        } else {
            lastName = compileEntityName( null, record.getName(),  null);
        }
        return normalize(lastName);
    }

    /**
     *
     * @param record
     * @return last name for individuals or concatenation of other names if present
     *         or else fullname , full name for other types
     */

    public static String getLastName(Alias alias, Record record) {
        String lastName;
        if (record.getType() == RecordType.PERSON) {
            lastName = compilePersonLastName( alias.getFirstName(), alias.getMiddleName(), alias.getLastName(),
                    alias.getFullName(), alias.getSuffix());
        } else {
            lastName = compileEntityName( null, alias.getFullName(), null);
        }
        return normalize(lastName);
    }

    private static String normalize(String lastName) {
        if(lastName==null) {return "";}
        return lastName.replace(",", "").trim().toUpperCase();
    }

    private static String compilePersonLastName(String firstName, String middleName, String lastName, String name,
            String suffix) {
        if (!StringUtils.isEmpty(lastName)) {
            return collectNameFromParts(lastName, suffix);
        }
        if (StringUtils.isEmpty(middleName) && StringUtils.isEmpty(firstName)) {
            return name;
        }
        return collectNameFromParts(firstName, middleName, suffix);
    }

    private static String compileEntityName(String prefix, String name, String suffix) {
        return collectNameFromParts(prefix, name, suffix);
    }

    private static String collectNameFromParts(String... parts) {
        return Stream.of(parts).filter(StringUtils::isNotEmpty).collect(joining(" "));
    }

    public static boolean lastNameCanBeCompiled(Record record) {
        if(record.getType() == RecordType.PERSON && record instanceof PersonRecord) {
            PersonRecord person =(PersonRecord)record;
            return existsNonEmptyIn(person.getLastName(),person.getFirstName(),person.getMiddleName(),person.getName(),person.getSuffix());
        }
        else {
            return StringUtils.isNotEmpty(record.getName());
        }
    }

    public static boolean lastNameCanBeCompiled(Alias alias, Record record) {
        if (record.getType() == RecordType.PERSON) {
            return existsNonEmptyIn(alias.getLastName(), alias.getFirstName(), alias.getMiddleName(),
                    alias.getFullName(),alias.getSuffix());
        } else {
            return StringUtils.isNotEmpty(alias.getFullName());
        }
    }

    private static boolean existsNonEmptyIn(String ... strings) {
        return Stream.of(strings)
                .filter(StringUtils::isNotEmpty)
                .map(p->Boolean.TRUE)
                .findAny().orElse(Boolean.FALSE);
    }

}
