-- SEC-11: logout বা password change-এর পরেও পুরনো access token ১৫ মিনিট বাঁচত।
-- এখন প্রতি ইউজারের একটা token_version রাখা হয়। JWT-তে "ver" claim হিসেবে যায়।
-- version বাড়ালে আগের সব access token সাথে সাথে অচল হয়ে যায়।

ALTER TABLE users ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;
