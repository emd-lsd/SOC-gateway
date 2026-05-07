INSERT INTO roles(id, name, permissions)
VALUES
    (3, 'OPERATOR', '{"incidents":["read","write"],"tpp":["read","write"],"settings":["read"],"users":["read"]}'::jsonb)
ON CONFLICT (id) DO NOTHING;
