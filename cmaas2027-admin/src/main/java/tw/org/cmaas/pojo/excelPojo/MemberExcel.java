package tw.org.cmaas.pojo.excelPojo;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MemberExcel {

	@ExcelProperty("名字")
	private String firstName;

	@ExcelProperty("姓氏")
	private String lastName;

	@ExcelProperty("護照號碼 OR 台灣身分證字號")
	private String idCard;

	@ExcelProperty("中文姓名")
	private String chineseName;

	@ExcelProperty("E-Mail")
	private String email;

	@ExcelProperty("單位(所屬的機構)")
	private String affiliation;

	@ExcelProperty("職稱")
	private String jobTitle;

	@ExcelProperty("國家")
	private String country;

	@ExcelProperty("電話號碼")
	private String phone;

	// Entity中為Integer , Excel 為String 
	@ExcelProperty("會員資格")
	private String category;

	@ExcelProperty("收據抬頭統編")
	private String receipt;

	@ExcelProperty("餐食調查")
	private String food;

	@ExcelProperty("飲食禁忌")
	private String foodTaboo;

	@ExcelProperty("專業證照號碼(例如醫師證、中醫師證、護理師證)")
	private String professionalNumber;
	
	@ExcelProperty("學會會員編號")
	private String organizationNumber;
	
	@ExcelProperty("報名場次代號(原始)")
	private String workshopCodes;

	// 以下每個場次各佔一個欄位,有報名為"V",沒報名為空白,方便Excel 篩選與統計
	// 主會議排在工作坊場次之前
	@ExcelProperty("1/24 主會議(MAIN)")
	private String workshopMAIN;

	@ExcelProperty("1/23 早上A場(WSA001)")
	private String workshopWSA001;

	@ExcelProperty("1/23 下午A場(WSA002)")
	private String workshopWSA002;

	@ExcelProperty("1/23 早上B場(WSB001)")
	private String workshopWSB001;

	@ExcelProperty("1/23 下午B場(WSB002)")
	private String workshopWSB002;

	@ExcelProperty("是否繳交常年會費")
	private String membershipDuesStatus;

	// Entity中為Integer , Excel 為String
	@ExcelProperty("是否申請中醫師教育學分")
	private String applyForCME;

	@ExcelProperty("註冊時間")
	private LocalDateTime createDate;
	
	// Entity中為Integer , Excel 為String 
	@ExcelProperty("付款狀態")
	private String status;

	@ExcelProperty("註冊費金額")
	private BigDecimal registrationFee;
	
}
