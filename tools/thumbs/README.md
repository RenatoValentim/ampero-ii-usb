# Model pictures

One picture per effect model (pedals, wahs, amps, cabinets, IR speakers, instruments), drawn for this app
from each model's name and the real-gear reference in `alg.json`. No third-party artwork.

    node tools/thumbs/render.js && python3 tools/thumbs/webp.py

writes `app/src/main/assets/thumbs/<code as 8 hex digits>.webp` (User IRs share `user_ir.webp`).
`ModelThumbsTest` fails when a model in `alg.json` has no picture.

Fonts in `fonts/` (Black Ops One, Pacifico, Righteous, Bungee, Oswald, Roboto) are SIL Open Font License
fonts from Google Fonts (packaged by Fontsource); they are only used to render the pictures.
