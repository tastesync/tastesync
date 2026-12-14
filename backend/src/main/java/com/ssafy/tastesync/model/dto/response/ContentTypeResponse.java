package com.ssafy.tastesync.model.dto.response;

import com.ssafy.tastesync.model.dto.ContentType;

public record ContentTypeResponse(Integer contentTypeId, String contentTypeName) {

    public static ContentTypeResponse from(ContentType type) {
        return new ContentTypeResponse(type.getContentTypeId(), type.getContentTypeName());
    }
}
