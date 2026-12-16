import json
S = (" Award-winning sports photograph in the spirit of top sports photojournalism awards. Photorealistic, real camera optics,"
     " natural skin texture, real fabric and sweat, sharp focus on the athlete. Single fictional athlete, Korean, early 20s."
     " Plain unbranded sportswear: no text, no logos, no numbers, no flags, no watermark anywhere in the image."
     " Square 1:1 composition, the athlete large and centred, readable even as a small thumbnail.")
P = {
 1: ("sprint", "A female sprinter explodes out of the starting blocks at the instant of the first push, body driving forward almost parallel to the track, arms pumping, captured from a low front three-quarter angle at track height with a 200 mm lens. Night stadium: one hard floodlight behind her draws a bright rim of light around her silhouette; the background falls to near black. Tiny rubber granules from the track float in the light."),
 2: ("long-jump", "A male long jumper at the moment of landing in the sand pit, legs thrust forward, arms swinging back, a huge burst of sand frozen in mid-air around him. Low angle from the edge of the pit, warm late-afternoon sun directly behind him so the flying sand glows gold; dark blurred stands behind."),
 3: ("high-jump", "A female high jumper arched backwards over the bar in a perfect Fosbury flop, seen from below against a clean deep-blue sky with one small white cloud; the bar is a thin line across the frame; strong sun rim-lighting her body."),
 4: ("swimming", "A male swimmer in the butterfly stroke at the top of his breath, shot head-on at water level: arms spread wide like wings, sheets and droplets of water frozen in mid-air, dark pool water, overhead light making every droplet sparkle; plain swim cap and goggles."),
 5: ("diving", "A female platform diver frozen mid-air in a tight pike, body folded, toes pointed, against the dark background of an unlit indoor diving hall; a single spotlight from the side sculpts her form; a few water drops trail from her hair."),
 6: ("short-track", "A male short-track speed skater leaning deep into a corner, his left hand brushing the ice, body nearly horizontal, ice shavings spraying from the blade; low angle at ice level, the boards behind blurred by panning; cold blue-white arena light; plain skinsuit and helmet."),
 7: ("basketball", "A male basketball player soaring for a one-handed dunk, captured from directly below the rim looking up, ball about to go through the net, his body stretched against the dark ceiling of an empty gym lit by a single overhead spotlight; dust and sweat particles in the light."),
 8: ("soccer", "A female footballer performing an acrobatic bicycle kick in heavy rain under night floodlights, body horizontal in mid-air, ball just leaving her boot, raindrops splashing off her, dark stadium background, backlight turning the rain into silver lines."),
 9: ("volleyball", "A female volleyball player at the peak of a spike, arm whipping down, palm meeting the ball, body arched like a bow, side view at the height of the net, dark arena background, hard light from above highlighting her muscles and the ball."),
 10: ("tennis", "A male tennis player at the full stretch of his serve, racket high behind his head, ball tossed above, back arched, shot from a low angle with the late sun directly behind him creating a strong rim light and a soft flare, dark shadowed background."),
 11: ("badminton", "A female badminton player at the top of a jump smash, racket whipping forward, shuttlecock frozen just off the strings, in a dark indoor hall with a single shaft of light from a high window cutting through dust in the air."),
 12: ("table-tennis", "A male table tennis player hitting a powerful forehand loop, the ball frozen as a small white sphere right off the paddle, sweat flying from his hair, pure black background, crisp side light; low angle at table height."),
 13: ("baseball", "A male baseball pitcher at the instant of release, throwing arm extended forward, front leg planted, dirt kicking up from the mound, night game under stadium lights with deep shadows, low side angle with a long telephoto lens, background dissolved into dark bokeh."),
 14: ("taekwondo", "A female taekwondo athlete in a white dobok and black belt executing a spinning back kick, leg fully extended at head height, fabric snapping, belt ends flying, against a pure black background with a single hard side light; fine dust in the air."),
 15: ("boxing", "A male boxer landing a straight right on a heavy bag in a dark old gym, the bag deforming, a spray of sweat droplets frozen in a hard overhead light, intense focus on his face, background in deep shadow."),
 16: ("fencing", "A female fencer in a full lunge, blade extended, white uniform and mesh mask, against a completely black background, strong side light carving the folds of the white suit, slight motion blur only on the blade tip."),
 17: ("rings", "A male gymnast holding an iron cross on the still rings, arms straight out, body rigid, chalk dust drifting in a single top light, dark arena background, shot slightly from below."),
 18: ("ribbon", "A female rhythmic gymnast in a split leap, her long ribbon swirling in a perfect spiral around her, a dark stage with one spotlight; the ribbon shows a slight motion blur while her body is sharp."),
 19: ("weightlifting", "A female weightlifter in the catch of a snatch, barbell locked overhead, deep squat, a cloud of chalk bursting from her hands, dark gym, hard top light, plain black plates without markings."),
 20: ("climbing", "A male climber mid-dyno on an overhanging bouldering wall, both hands leaving the holds, body flying toward the next hold, a puff of chalk in the air, strong side light, dark background."),
 21: ("cycling", "A female track cyclist leaning on the steep wooden banking of a velodrome, low angle at track level, panning shot: the wooden boards streak into motion blur while she stays sharp, cool arena light, plain helmet and skinsuit."),
}
def req(i):
    return {"index": i, "params": {"model": "nano_banana_3", "aspect_ratio": "1:1", "use_case": "people_lifestyle", "prompt": P[i][1] + S}}
json.dump({"names": {i: P[i][0] for i in P},
           "test": {"requests": [req(i) for i in (1, 4, 7, 14)]},
           "rest_a": {"requests": [req(i) for i in (2, 3, 5, 6, 8, 9, 10, 11, 12)]},
           "rest_b": {"requests": [req(i) for i in (13, 15, 16, 17, 18, 19, 20, 21)]}},
          open("plan.json", "w"), ensure_ascii=False, indent=1)
print(len(P), "prompts; test", [r["index"] for r in json.load(open("plan.json"))["test"]["requests"]])
