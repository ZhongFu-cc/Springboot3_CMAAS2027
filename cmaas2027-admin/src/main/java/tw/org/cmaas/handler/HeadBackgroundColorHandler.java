package tw.org.cmaas.handler;

import java.util.Set;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Workbook;

import com.alibaba.excel.constant.OrderConstant;
import com.alibaba.excel.write.handler.CellWriteHandler;
import com.alibaba.excel.write.handler.context.CellWriteHandlerContext;

/**
 * EasyExcel 寫出處理器:<br>
 * 只針對「指定標題」的表頭欄位換底色, 其餘欄位維持EasyExcel 的預設樣式(灰色底)
 */
public class HeadBackgroundColorHandler implements CellWriteHandler {

	/** 要換底色的表頭標題,需與 @ExcelProperty 的字串完全一致 */
	private final Set<String> targetHeadNames;

	/** 底色的顏色索引, 例如 IndexedColors.PALE_BLUE.getIndex() */
	private final short backgroundColorIndex;

	/** 樣式快取,避免每個儲存格都新建樣式(Excel 單一檔案的樣式數量有上限) */
	private CellStyle cachedStyle;

	public HeadBackgroundColorHandler(Set<String> targetHeadNames, short backgroundColorIndex) {
		this.targetHeadNames = targetHeadNames;
		this.backgroundColorIndex = backgroundColorIndex;
	}

	/**
	 * 執行順序要排在EasyExcel 填樣式(FILL_STYLE)之後,<br>
	 * 否則預設的表頭樣式會把我們設的底色覆蓋掉
	 */
	@Override
	public int order() {
		return OrderConstant.FILL_STYLE + 1;
	}

	@Override
	public void afterCellDispose(CellWriteHandlerContext context) {

		// 1.只處理表頭列
		if (!Boolean.TRUE.equals(context.getHead())) {
			return;
		}

		Cell cell = context.getCell();

		// 2.比對標題文字,不在指定清單內就不動它,保留預設樣式
		if (cell == null || cell.getCellType() != CellType.STRING
				|| !targetHeadNames.contains(cell.getStringCellValue())) {
			return;
		}

		// 3.沿用EasyExcel 預設的表頭樣式(粗體、置中等),只覆蓋底色
		if (cachedStyle == null) {
			Workbook workbook = cell.getSheet().getWorkbook();
			CellStyle style = workbook.createCellStyle();
			style.cloneStyleFrom(cell.getCellStyle());
			style.setFillForegroundColor(backgroundColorIndex);
			style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
			cachedStyle = style;
		}

		cell.setCellStyle(cachedStyle);

	}

}
