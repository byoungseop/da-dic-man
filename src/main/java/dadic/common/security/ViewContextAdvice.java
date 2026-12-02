package dadic.common.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import jakarta.servlet.http.HttpServletRequest;

/** 모든 화면의 상단·왼쪽 메뉴가 쓰는 값을 모델에 넣는다 */
@ControllerAdvice
@ConditionalOnWebApplication
public class ViewContextAdvice {

    @ModelAttribute("ctx")
    public ViewContext viewContext(HttpServletRequest request) {
        return (ViewContext) request.getAttribute(ViewContext.ATTR);
    }
}
