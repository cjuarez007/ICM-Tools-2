//package com.icmtools.login.services;
//
////import com.icmtools.backend.appcode.User;
//import jakarta.servlet.http.HttpServletRequest;
//
//import org.springframework.context.annotation.Profile;
//import org.springframework.http.ResponseEntity;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RestController;
//
//@RestController
//@Profile({"dev", "qa"})
//@RequestMapping("/login")
//public class LoginController {
//
//    @PostMapping
//    public ResponseEntity<Void> login(HttpServletRequest request) {
//        User user = new User();
//        user.setEmail("generico@oxxo.com");
//        user.setModel("DEBUG");
//        if (request.getSession(false) != null) {
//            request.changeSessionId();
//        }
//        request.getSession().setAttribute("User", user);
//        return ResponseEntity.noContent().build();
//    }
//}
