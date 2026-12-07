// BAGO: Tailwind CSS config na may kulay para sa 4 decks at neon/minimal themes
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        deckA: '#00E5FF',
        deckB: '#FF2E93',
        deckC: '#FFB300',
        deckD: '#76FF03',
        clubBg: '#090B10',
        clubPanel: '#121622',
        clubBorder: '#262E42'
      }
    }
  },
  plugins: []
};
