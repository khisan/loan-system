package com.loan.loan_system.service;

import com.loan.loan_system.entity.User;
import com.loan.loan_system.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import com.loan.loan_system.security.JwtUtil;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor 
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    // 3. Return String Token (Bukan cuma boolean)
    public String login(String email, String password, Boolean rememberMe) {
        User user = userRepository.findByEmail(email).orElse(null);

        // Cek user ada DAN cocokkan password yang ter-hash
        if (user != null && passwordEncoder.matches(password, user.getPassword())) {
            return jwtUtil.generateToken(email, user.getRole(), user.getId(), Boolean.TRUE.equals(rememberMe));
        }

        return null;
    }

    public boolean register(String email, String password) {
        // Cek dengan existsByEmail
        if (userRepository.existsByEmail(email)) {
            return false;
        }

        User user = new User();
        user.setEmail(email);
        // 4. Hash password sebelum disimpan ke Database!
        user.setPassword(passwordEncoder.encode(password));
        user.setRole("user");

        userRepository.save(user);
        return true;
    }
}