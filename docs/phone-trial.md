# Comparing keyboards by hand

Use this check to answer the question the emulator cannot settle. Which keyboard makes everyday typing easiest on your thumbs?

## Setup

Use a [6.1-inch iPhone 14](https://support.apple.com/en-gb/111850) at default zoom and an Android phone of similar usable width. Start with English (UK), portrait, standard text size and the same grip. Measure usable width in millimetres. Record the device model, OS, display zoom, navigation mode, keyboard name and version, whether it has learned your vocabulary, and the state of autocorrect, suggestions and swipe input. Keep personal profiles intact. Use a fresh test profile for a controlled comparison.

Use a blank offline note. Do not send anything. Use the same note editor on Android for both keyboards. On each day, type all twenty messages using each keyboard. Cycle the starting keyboard each message (GadgetBoard, Gboard, iPhone, then Gboard, iPhone, GadgetBoard and so on). Reverse the order on day two. Take breaks between blocks of five. For a shorter comparison, use just GadgetBoard and your preferred keyboard and alternate which one goes first.

Time from the first tap until the message reads correctly. Ignore the time to open the editor or switch keyboards. Count unintended taps, unwanted replacements, manual repairs and any error left in the message separately. Count a backspace followed by retyping as one repair. Count choosing a word from suggestions as a repair only when fixing an error. Record pain, reach, accidental taps and vibration comfort in your own words.

## Twenty messages

1. I’ll meet you outside the station.
2. Please check the colour before ordering.
3. Their tickets are over there.
4. I definitely need a coffee.
5. Are we still on for tomorrow?
6. It’s quieter in the morning.
7. Could you pick up some biscuits?
8. I’m looking for the nearest pharmacy.
9. The parcel should arrive by Friday.
10. Thanks for the recommendation!
11. It’s a five-minute walk to the café.
12. Did you receive my message?
13. I’ll be there at 7.30 pm.
14. We need a separate receipt.
15. I can’t remember the address.
16. How much is a return to York?
17. My favourite programme starts soon.
18. There’s plenty of room in the car.
19. Please send the photos when you can.
20. Have a good weekend 😊

## Results

Keep the measurements local. The [blank CSV](phone-trial.csv) needs only scores, never the typed text. Compare medians separately for each day and combine the two days only after checking for fatigue and order effects. The target is no more repairs than the preferred keyboard and a median time no more than 10% longer. Report unfinished messages and any physical discomfort independently. A fast keyboard with frequent unwanted changes fails the repair target.

Repeat a few messages using real thumb swipes. Check dragging the spacebar, correcting the wrong word, rapid shift, caps lock, number entry, undo, copying, editing a long message and returning from dictation. Test vibration on and off, both hands and one hand, and TalkBack with actual speech enabled. Record missed controls or unclear announcements.

## Score the trial locally

Make a copy of the scorecard in the ignored test output directory. Leave untried rows blank. Use zero for a count you measured as zero. The summary compares each day separately and withholds the time and repair verdict until both keyboards have all 20 messages correct. Notes stay in the file.

```sh
mkdir -p tools/typing-lab/out
cp -n docs/phone-trial.csv tools/typing-lab/out/phone-trial.csv
# Fill in the local copy, then run
python3 tools/typing-lab/phone_trial.py tools/typing-lab/out/phone-trial.csv
```

## Current evidence

The public iPhone reference and the controlled Android runs cover geometry and software behaviour. No physical comparison scores have been entered. An emulator cannot measure the feel of a vibration, a thumb's contact area or two days of human typing.
