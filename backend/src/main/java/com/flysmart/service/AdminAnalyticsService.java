package com.flysmart.service;

import com.flysmart.dto.admin.AdminAnalyticsResponse;

/**
 * Aggregated operational and revenue analytics for administrators.
 */
public interface AdminAnalyticsService {

    AdminAnalyticsResponse getAnalytics();
}
