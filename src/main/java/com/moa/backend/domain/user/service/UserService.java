package com.moa.backend.domain.user.service;

import com.moa.backend.domain.user.dto.AgreementRequest;
import com.moa.backend.domain.user.dto.UserResponse;
import com.moa.backend.domain.user.entity.User;
import com.moa.backend.domain.user.repository.UserRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moa.backend.domain.user.enums.UserStatus;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public User prepareWebexUser(String issuer, String subject, String email, String name, String webexUserId) {
        userRepository.registerIfAbsent(issuer, subject, email, name, webexUserId);
        User user = userRepository.findForSignup(issuer, subject).orElseThrow();
        user.initializeStatus();
        return user;
    }

    @Transactional
    public Long registerWithAgreements(String issuer, String subject, String email, String name, String webexUserId, boolean marketing) {
        userRepository.registerIfAbsent(issuer, subject, email, name, webexUserId);
        User user = userRepository.findForSignup(issuer, subject).orElseThrow();
        user.initializeStatus();

        if (user.getStatus() == UserStatus.PENDING) {
            user.agreeToTerms(marketing);
        }

        return user.getId();
    }

    public boolean hasCompletedSignup(Long userId) {
        return userRepository.existsByIdAndTermsAgreedAtIsNotNull(userId);
    }

    public UserResponse getUser(Long userId) {
        return UserResponse.from(userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND)));
    }

    public void validateAgreements(AgreementRequest request) {
        if (request.getServiceTerms() == null || request.getPrivacy() == null || request.getVoiceCollection() == null || request.getMarketing() == null) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        if (!request.getServiceTerms() || !request.getPrivacy() || !request.getVoiceCollection()) {
            throw new CustomException(ErrorCode.REQUIRED_AGREEMENT_MISSING);
        }
    }
}
