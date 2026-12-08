package com.bnpp.regliss.exporter.writer.format.regular;

import com.bnpp.regliss.exporter.writer.ExportPageData;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@AllArgsConstructor
public class RegularExportPageData extends ExportPageData {

	@Getter
	private final List<RegularExportElementData> recordsData;

}
