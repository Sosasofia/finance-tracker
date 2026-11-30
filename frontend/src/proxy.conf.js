const { env } = require("process");

const target = env.ASPNETCORE_HTTPS_PORT
  ? `https://localhost:${env.ASPNETCORE_HTTPS_PORT}`
  : env.ASPNETCORE_URLS
    ? env.ASPNETCORE_URLS.split(";")[0]
    : "https://localhost:7036";

const cardServiceTarget = env.CARD_SERVICE_HTTPS_PORT
  ? `https://localhost:${env.CARD_SERVICE_HTTPS_PORT}`
  : env.CARD_SERVICE_URLS
    ? env.CARD_SERVICE_URLS.split(";")[0]
    : "http://localhost:8081";

const PROXY_CONFIG = [
  {
    context: ["/api"],
    target,
    secure: false,
    changeOrigin: true,
    logLevel: "debug",
  },
  {
    context: ["/card-service"],
    target: cardServiceTarget,
    pathRewrite: { "^/card-service": "" },
    changeOrigin: true,
    logLevel: "debug",
  },
];

module.exports = PROXY_CONFIG;
