CREATE TABLE IF NOT EXISTS province_message (
    id INT PRIMARY KEY AUTO_INCREMENT,
    province VARCHAR(50) NOT NULL,
    message TEXT NOT NULL,
    image_url VARCHAR(255),
    create_time DATETIME NOT NULL
);