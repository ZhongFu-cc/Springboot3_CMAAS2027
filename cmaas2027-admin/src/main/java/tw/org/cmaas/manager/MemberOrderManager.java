package tw.org.cmaas.manager;

import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.poi.ss.usermodel.IndexedColors;
import org.springframework.stereotype.Component;

import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import tw.org.cmaas.constants.WorkshopConstants;
import tw.org.cmaas.convert.MemberConvert;
import tw.org.cmaas.enums.OrderStatusEnum;
import tw.org.cmaas.enums.TagTypeEnum;
import tw.org.cmaas.handler.HeadBackgroundColorHandler;
import tw.org.cmaas.helper.RegistrationFeeCalculator;
import tw.org.cmaas.helper.TagAssignmentHelper;
import tw.org.cmaas.pojo.BO.MemberExcelRaw;
import tw.org.cmaas.pojo.DTO.OfflineTransferDTO;
import tw.org.cmaas.pojo.VO.MemberOrderVO;
import tw.org.cmaas.pojo.VO.MemberTagVO;
import tw.org.cmaas.pojo.VO.MemberVO;
import tw.org.cmaas.pojo.entity.Attendees;
import tw.org.cmaas.pojo.entity.Member;
import tw.org.cmaas.pojo.entity.Orders;
import tw.org.cmaas.pojo.excelPojo.MemberExcel;
import tw.org.cmaas.service.AttendeesService;
import tw.org.cmaas.service.AttendeesTagService;
import tw.org.cmaas.service.MemberService;
import tw.org.cmaas.service.MemberTagService;
import tw.org.cmaas.service.OrdersService;
import tw.org.cmaas.service.TagService;

/**
 * 管理會員 和 訂單的需求,<br>
 * 以及成為與會者流程組裝
 */
@Component
@RequiredArgsConstructor
public class MemberOrderManager {

	/** Excel 中場次欄位,有報名時填入的標記 */
	private static final String WORKSHOP_MARK = "V";

	/**
	 * 要套用淺藍色表頭的欄位標題<br>
	 * 必須與 MemberExcel 上對應的 @ExcelProperty 字串完全一致
	 */
	private static final Set<String> WORKSHOP_HEAD_NAMES = Set.of("1/24 主會議(MAIN)", "1/23 早上A場(WSA001)",
			"1/23 下午A場(WSA002)", "1/23 早上B場(WSB001)", "1/23 下午B場(WSB002)");

	private final TagAssignmentHelper tagAssignmentHelper;
	private final MemberConvert memberConvert;
	private final MemberService memberService;
	private final MemberTagService memberTagService;
	private final OrdersService ordersService;
	private final AttendeesService attendeesService;
	private final AttendeesTagService attendeesTagService;
	private final TagService tagService;

	// --------------------------- 查詢相關 ---------------------------------------

	/**
	 * 拿到帶有註冊費繳費狀態的VO對象
	 * 
	 * @param memberId
	 * @return
	 */
	public MemberVO getMemberVO(Long memberId) {

		Member member = memberService.getMember(memberId);
		MemberVO vo = memberConvert.entityToVO(member);

		Orders registrationOrder = ordersService.getRegistrationOrderByMemberId(memberId);
		vo.setStatus(registrationOrder.getStatus());
		return vo;

	}

	/**
	 * 獲得訂單狀態的會員人數
	 * 
	 * @param status
	 * @return
	 */
	public Integer getMemberOrderCount(Integer status) {

		// 1.查找符合訂單狀態的訂單
		List<Orders> registrationOrderList = ordersService.getRegistrationOrderListByStatus(status);

		// 2.返回當前訂單狀態的會員總人數
		return memberService.getMemberOrderCount(registrationOrderList);

	}

	/**
	 * 獲得會員及其訂單的VO對象
	 * 
	 * @param page
	 * @param status
	 * @param queryText
	 * @return
	 */
	public IPage<MemberOrderVO> getMemberOrderVO(Page<Orders> page, Integer status, String queryText) {
		// 1.根據分頁 和 訂單狀態, 拿到分頁對象
		Page<Orders> orderPage = ordersService.getRegistrationOrderPageByStatus(page, status);

		// 2.再把訂單分頁 和 會員的查詢條件放入,拿到VO對象並返回
		IPage<MemberOrderVO> memberOrderVO = memberService.getMemberOrderVO(orderPage, status, queryText);
		return memberOrderVO;
	}

	/**
	 * 適用於不使用金流,人工審核<br>
	 * 獲得未付款的 會員及其訂單的VO對象
	 * 
	 * @param page
	 * @param queryText
	 * @return
	 */
	public IPage<MemberTagVO> getUnpaidMemberPage(Page<Member> page, String country, String queryText) {

		// 1.獲取未付款的個人訂單 (外國團體報名不在此限)
		List<Orders> unpaidRegistrationOrderList = ordersService.getUnpaidRegistrationOrderList();

		// 2.獲取未付款的分頁對象
		IPage<MemberTagVO> unpaidMemberPage = memberService.getUnpaidMemberPage(page, unpaidRegistrationOrderList,
				country, queryText);
		return unpaidMemberPage;
	}

	/**
	 * 離線/人工 匯款<br>
	 * 使用者送出確認，等待管理員審核
	 * 
	 * @param offlineTransferDTO
	 */
	public void offlineTransfer(OfflineTransferDTO offlineTransferDTO) {

		Orders order = ordersService.getOrders(offlineTransferDTO.getOrderId());
		Member member = memberService.getMember(order.getMemberId());

		// 修改會員卡號末五碼，不管新舊，理論上就是以這個為準
		member.setRemitAccountLast5(offlineTransferDTO.getRemitAccountLast5());
		memberService.updateById(member);

		// 不管狀態為何,觸發則將訂單狀態改為 付款-待確認
		order.setStatus(OrderStatusEnum.PENDING_CONFIRMATION.getValue());

		// 更新訂單狀態 , 改為已付款-確認中
		ordersService.updateById(order);

	}

	/**
	 * 管理者手動更改付款狀態<br>
	 * 適用於非系統金流收款的狀態<br>
	 * 變更成付款狀態時,新增進與會者名單,並配置Tag
	 * 
	 * @param memberId
	 */
	public void approveUnpaidMember(Long memberId) {
		// 1.新會員的註冊費訂單狀態 => 已付款
		ordersService.approveUnpaidMember(memberId);

		// 2.拿到Member資訊
		Member member = memberService.getMember(memberId);

		// 3.由後台新增的Member , 自動付款完成，新增進與會者名單
		Attendees attendees = attendeesService.addAttendees(member);

		// 4.獲取當下與會者群體的Index,進行與會者標籤分組
		tagAssignmentHelper.assignTag(attendees.getAttendeesId(), attendeesService::getAttendeesGroupIndex,
				tagService::getOrCreateAttendeesGroupTag, attendeesTagService::addAttendeesTag);

		// 5.移除會員 註冊費未付款 Tag
		tagAssignmentHelper.removeGroupTagsByPattern(member.getMemberId(), TagTypeEnum.MEMBER.getType(), "註冊費未付款",
				tagService::getTagIdsByTypeAndNamePattern, memberTagService::removeTagsFromMember);

	}

	/**
	 * 下載所有會員列表, 其中包含他們當前的付款狀態
	 * 
	 * @param response
	 * @throws IOException
	 */
	public void downloadExcel(HttpServletResponse response) throws IOException {
		// 1.設置Excel 檔案資訊
		response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		response.setCharacterEncoding("utf-8");
		// 这里URLEncoder.encode可以防止中文乱码 ， 和easyexcel没有关系
		String fileName = URLEncoder.encode("會員名單", "UTF-8").replaceAll("\\+", "%20");
		response.setHeader("Content-disposition", "attachment;filename*=" + fileName + ".xlsx");

		// 2.獲取 會員ID-註冊費訂單 的映射對象
		Map<Long, Orders> ordersMap = ordersService.getRegistrationOrderMapByMemberId();

		// 3.高效率獲取所有會員資料
		List<Member> memberList = memberService.getMembersEfficiently();

		// 4.遍歷會員資料,組裝excelVO對象
		List<MemberExcel> excelData = memberList.stream().map(member -> {
			// 4-1 獲取該會員的訂單
			Orders orders = ordersMap.get(member.getMemberId());

			// 4-2 轉換設置資料
			MemberExcelRaw memberExcelRaw = memberConvert.entityToExcelRaw(member);
			memberExcelRaw.setStatus(orders.getStatus());
			memberExcelRaw.setRegistrationFee(orders.getTotalAmount());
			MemberExcel memberExcel = memberConvert.memberExcelRawToExcel(memberExcelRaw);

			// 4-3 將逗號分隔的場次代號,拆成每個場次各一個欄位
			fillWorkshopColumns(memberExcel, member.getWorkshopCodes());

			return memberExcel;

		}).toList();

		// 5.輸出成Excel,只有場次欄位的表頭套用淺藍色底
		EasyExcel.write(response.getOutputStream(), MemberExcel.class)
				.registerWriteHandler(new HeadBackgroundColorHandler(WORKSHOP_HEAD_NAMES,
						IndexedColors.PALE_BLUE.getIndex()))
				.sheet("會員列表")
				.doWrite(excelData);

	}

	/**
	 * 將資料庫中以逗號分隔的 workshopCodes, 拆成Excel 上每個場次各一欄,<br>
	 * 有報名的欄位填入 "V", 沒報名的保持空白, 方便Excel 做篩選與統計
	 *
	 * @param memberExcel   要填值的Excel 對象
	 * @param workshopCodes 例如 "WSA001,WSA002,MAIN"
	 */
	private void fillWorkshopColumns(MemberExcel memberExcel, String workshopCodes) {

		List<String> codeList = RegistrationFeeCalculator.parseWorkshopCodes(workshopCodes);

		for (String code : codeList) {
			switch (code) {
			case "WSA001" -> memberExcel.setWorkshopWSA001(WORKSHOP_MARK);
			case "WSA002" -> memberExcel.setWorkshopWSA002(WORKSHOP_MARK);
			case "WSB001" -> memberExcel.setWorkshopWSB001(WORKSHOP_MARK);
			case "WSB002" -> memberExcel.setWorkshopWSB002(WORKSHOP_MARK);
			case WorkshopConstants.MAIN_CONFERENCE_CODE -> memberExcel.setWorkshopMAIN(WORKSHOP_MARK);
			default -> {
				// 未知代號不處理,原始代號欄位仍保留完整字串
			}
			}
		}

	}

}
