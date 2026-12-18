package com.eventqr.service;

import com.eventqr.dto.ProfileUpdateRequest;
import com.eventqr.exception.BusinessValidationException;
import com.eventqr.exception.ResourceNotFoundException;
import com.eventqr.model.Account;
import com.eventqr.repository.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);
    private static final Set<String> ALLOWED_SELF_REGISTER_ROLES = Set.of("user", "organizer");

    private final AccountRepository accountRepo;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    public AuthService(AccountRepository accountRepo, PasswordEncoder passwordEncoder) {
        this.accountRepo = accountRepo;
        this.passwordEncoder = passwordEncoder != null ? passwordEncoder : new BCryptPasswordEncoder();
    }

    public AuthService(AccountRepository accountRepo) {
        this(accountRepo, new BCryptPasswordEncoder());
    }

    @Transactional
    public boolean register(Account account) {
        if (account == null || account.getEmail() == null || account.getEmail().isBlank()) {
            return false;
        }

        String normalizedEmail = account.getEmail().trim().toLowerCase();
        account.setEmail(normalizedEmail);

        if (accountRepo.findByEmail(normalizedEmail).isPresent()) {
            return false;
        }

        String rawRole = account.getRole();
        if (rawRole == null || rawRole.isBlank()) {
            account.setRole("user");
        } else {
            String normalizedRole = rawRole.trim().toLowerCase();
            if (!ALLOWED_SELF_REGISTER_ROLES.contains(normalizedRole)) {
                throw new BusinessValidationException("Vai trò đăng ký không hợp lệ (chỉ cho phép user hoặc organizer)");
            }
            account.setRole(normalizedRole);
        }

        if (account.getPassword() != null && !account.getPassword().isBlank()) {
            account.setPassword(passwordEncoder.encode(account.getPassword()));
        }

        account.setActive(true);
        LocalDateTime now = LocalDateTime.now();
        account.setCreatedAt(now);
        account.setUpdatedAt(now);

        accountRepo.save(account);
        logger.info("Registered account: {} (role={})", normalizedEmail, account.getRole());
        return true;
    }

    @Transactional(readOnly = true)
    public Optional<Account> login(String email, String password) {
        if (email == null || password == null) {
            return Optional.empty();
        }
        Optional<Account> accountOpt = accountRepo.findByEmail(email.trim().toLowerCase());
        if (accountOpt.isEmpty()) {
            accountOpt = accountRepo.findByEmail(email.trim());
        }
        if (accountOpt.isPresent()) {
            Account account = accountOpt.get();
            if (Boolean.FALSE.equals(account.getActive())) {
                return Optional.empty();
            }
            if (passwordEncoder.matches(password, account.getPassword())) {
                return Optional.of(account);
            }
        }
        return Optional.empty();
    }

    @Transactional(readOnly = true)
    public Account getAccountById(Long userId) {
        return accountRepo.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản có ID: " + userId));
    }

    @Transactional
    public Account updateProfile(Long userId, ProfileUpdateRequest request) {
        Account account = getAccountById(userId);

        if (request.getName() != null && !request.getName().isBlank()) {
            account.setName(request.getName().trim());
        }
        if (request.getPhone() != null) {
            account.setPhone(request.getPhone().trim());
        }

        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            if (request.getNewPassword().length() < 6) {
                throw new BusinessValidationException("Mật khẩu mới phải có ít nhất 6 ký tự");
            }
            if (request.getCurrentPassword() == null
                    || !passwordEncoder.matches(request.getCurrentPassword(), account.getPassword())) {
                throw new BusinessValidationException("Mật khẩu hiện tại không chính xác");
            }
            account.setPassword(passwordEncoder.encode(request.getNewPassword()));
        }

        account.setUpdatedAt(LocalDateTime.now());
        return accountRepo.save(account);
    }

    @Transactional(readOnly = true)
    public boolean existsByEmail(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        return accountRepo.findByEmail(email.trim().toLowerCase()).isPresent();
    }
}
