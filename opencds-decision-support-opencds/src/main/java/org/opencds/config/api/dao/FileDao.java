package org.opencds.config.api.dao;

import java.nio.file.Path;

import org.opencds.config.api.dao.file.CacheElement;
import org.opencds.config.api.dao.file.FileCacheElement;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public record FileDao(Path location)
{
    public CacheElement find(final String pk)
    {
        log.debug("Finding cache element {} at: {}", pk, location);
        return new FileCacheElement(pk, location);
    }
}
