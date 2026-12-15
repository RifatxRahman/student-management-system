-- CUS-02: স্কুল নিজের থিম রঙ বেছে নিতে পারে (খালি থাকলে আগের ডিফল্ট রঙ)
ALTER TABLE institutions ADD COLUMN theme_color VARCHAR(7) NULL AFTER head_title_en;
