package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.record.Record;
import com.bnpp.regliss.vo.export.ExportElementData;
import lombok.Data;

@Data
public class RegularExportElementData implements ExportElementData {

	private final Record record;
	private final Version version;
	private boolean isActive;


	public boolean recordIsDeletedInVersion(Version lastVersion) { return !lastVersion.getId().equals(version.getId()); }

	public RegularExportElementData(Record record, Version version) {
		this.record = record;
		this.version = version;
	}


	public RegularExportElementData(Record record, Version version, boolean isActive) {
		this(record, version);
		this.isActive = isActive;
	}
}
