package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.entity.Version;
import com.bnpp.regliss.entity.referential.FileExportMode;
import com.bnpp.regliss.exporter.writer.format.ExportFormatWriter;
import com.bnpp.regliss.exporter.writer.format.FileExportData;
import lombok.EqualsAndHashCode;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@EqualsAndHashCode(callSuper = true)
public class RegularFileExportData extends FileExportData {

	private final Map<Long, Version> recordsAndVersions;
	private final FileExportMode exportMode;

	public RegularFileExportData(Map<Long, Version> recordsAndVersions, FileExportMode exportMode, Version version) {
		super(version);
		this.recordsAndVersions = recordsAndVersions;
		this.exportMode = exportMode;
	}

	@Override
	public Set<Long> getRecordsIds() { return recordsAndVersions.keySet(); }

	@Override
	public String getExportType() { return "Regular export, MODE: " + exportMode; }

	@Override
	public List<? extends ExportFormatWriter> getWritersForRecord(Long recordId, List<? extends ExportFormatWriter> pagedFormatWriters) {
		return pagedFormatWriters;
	}

	public Set<Long> getVersionIds() {
		return recordsAndVersions.values().stream().map(Version::getId).collect(Collectors.toSet());
	}

	public Version getVersionForRecord(Long recordId) { return recordsAndVersions.get(recordId); }
}
