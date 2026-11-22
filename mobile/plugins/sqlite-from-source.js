const { withGradleProperties } = require('expo/config-plugins');

// El paquete trae un binario compilado contra otra versión del núcleo de Expo.
// Si esta propiedad existe, ese binario no se usa y SQLite se compila acá.
module.exports = function withSqliteFromSource(config) {
  return withGradleProperties(config, (config) => {
    const key = 'expo.sqlite.customBuildFlags';
    config.modResults = config.modResults.filter((item) => item.key !== key);
    config.modResults.push({
      type: 'property',
      key,
      value: '-DSQLITE_DQS=0',
    });
    return config;
  });
};
