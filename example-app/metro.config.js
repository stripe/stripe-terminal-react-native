// Learn more https://docs.expo.io/guides/customizing-metro
const dns = require('dns');
const { getDefaultConfig } = require('expo/metro-config');

// `expo start --localhost` listens on whatever "localhost" resolves to first. When
// that is the IPv6 loopback (::1), Android can't reach the dev server: `adb reverse`
// and the emulator's 10.0.2.2 alias both connect to 127.0.0.1.
dns.setDefaultResultOrder('ipv4first');

module.exports = getDefaultConfig(__dirname);
