SELECT EXISTS(SELECT 1 FROM category WHERE LOWER(name) = LOWER(:name) AND id != :excludeId)
