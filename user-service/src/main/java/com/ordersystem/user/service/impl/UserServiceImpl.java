package com.ordersystem.user.service.impl;

import com.ordersystem.user.dto.response.UserResponse;
import com.ordersystem.user.exception.UserNotFoundException;
import com.ordersystem.user.mapper.UserMapper;
import com.ordersystem.user.repository.UserRepository;
import com.ordersystem.user.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserServiceImpl(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        return userRepository.findById(id)
                .map(userMapper::toResponse)
                .orElseThrow(() -> new UserNotFoundException("User not found with id: " + id));
    }
}
