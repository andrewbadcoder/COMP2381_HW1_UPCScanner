package HW1;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import javax.imageio.ImageIO;

// This is the starting version of the UPC-A scanner
//   that needs to be filled in for the homework

public class UPCstarting {
	
	//--------------------------------------------
	// Scan in the bit pattern from the image
	// Takes the filename of the image
	// Returns an int array of the 95 scanned bits
	//--------------------------------------------
	public static int[] scanImage(String filename) {
		try {
			BufferedImage image = ImageIO.read(new File(filename));
			int[] scanPattern = new int[95];
			
			// Scan along the vertical middle of the image
			int y = image.getHeight() / 2;
			int width = image.getWidth();
			
			int startPixel = -1;
			int endPixel = -1;
	
			// Find the first black pixel from the left (start of barcode)
			for (int x = 0; x < width; x++) {
				if (new Color(image.getRGB(x, y)).getRed() < 128) {
					startPixel = x;
					break;
				}
			}
			
			// Find the last black pixel from the right (end of barcode)
			for (int x = width - 1; x >= 0; x--) {
				if (new Color(image.getRGB(x, y)).getRed() < 128) {
					endPixel = x;
					break;
				}
			}
			
			if (startPixel == -1 || endPixel == -1) {
				System.err.println("Error: Could not find barcode in image.");
				return null;
			}
	
			// Calculate the width of a single bar (module)
			double moduleWidth = (double)(endPixel - startPixel + 1) / 95.0;
	
			// Sample the color in the middle of each of the 95 modules
			for (int i = 0; i < 95; i++) {
				int sampleX = startPixel + (int)((i + 0.5) * moduleWidth);
				Color c = new Color(image.getRGB(sampleX, y));
				scanPattern[i] = (c.getRed() < 128) ? 1 : 0; // 1 for black, 0 for white
			}
			
			return scanPattern;
			
		} catch (IOException e) {
			System.err.println("Error reading image file: " + filename);
			e.printStackTrace();
			return null;
		}
	}
	
	//--------------------------------------------
	// Finds the matching digit for the given pattern
	// This is a helper method for decodeScan
	// Takes the full 95 scanned pattern as well as
	//   a starting location in that pattern where we
	//   want to look
	// Also takes in a boolean to indicate if this is a
	//   left or right pattern
	// Returns an int indicating which digit matches
	//   Any pattern that doesn't match anything will be -1
	//--------------------------------------------
	public static int matchPattern(int[] scanPattern, int startIndex, boolean left) {
		
		int[][] digitPat = {{0,0,0,1,1,0,1}, // 0
				            {0,0,1,1,0,0,1}, // 1	
				            {0,0,1,0,0,1,1}, // 2
				            {0,1,1,1,1,0,1}, // 3
				            {0,1,0,0,0,1,1}, // 4
				            {0,1,1,0,0,0,1}, // 5
				            {0,1,0,1,1,1,1}, // 6
				            {0,1,1,1,0,1,1}, // 7
				            {0,1,1,0,1,1,1}, // 8
				            {0,0,0,1,0,1,1}};// 9
		
		// Extract the 7-bit pattern from the full scan
		int[] patternToCheck = Arrays.copyOfRange(scanPattern, startIndex, startIndex + 7);

		for (int digit = 0; digit < digitPat.length; digit++) {
			if (left) { // L-Code: direct match
				if (Arrays.equals(patternToCheck, digitPat[digit])) {
					return digit;
				}
			} else { // R-Code: inverted match
				int[] invertedPat = new int[7];
				for (int i=0; i < 7; i++) {
					invertedPat[i] = 1 - digitPat[digit][i];
				}
				if (Arrays.equals(patternToCheck, invertedPat)) {
					return digit;
				}
			}
		}
		
		return -1; // No match found
	}
	
	//--------------------------------------------
	// Performs a full scan decode that turns all 95 bits
	//   into 12 digits
	// Takes the full 95 bit scanned pattern
	// Returns an int array of 12 digits
	//   If any digit scanned incorrectly it is returned as a -1
	// If the start, middle, or end patterns are incorrect
	//   it provides an error and exits
	//--------------------------------------------
	public static int[] decodeScan(int[] scanPattern) {
		int[] digits = new int[12];
		Arrays.fill(digits, -1); // Pre-fill with error value

		if (scanPattern == null || scanPattern.length != 95) {
			System.err.println("Error: Invalid scan pattern provided.");
			return digits;
		}

		// Check guard patterns
		boolean guardsOk = Arrays.equals(Arrays.copyOfRange(scanPattern, 0, 3), new int[]{1,0,1}) &&      // Start
						   Arrays.equals(Arrays.copyOfRange(scanPattern, 45, 50), new int[]{0,1,0,1,0}) && // Middle
						   Arrays.equals(Arrays.copyOfRange(scanPattern, 92, 95), new int[]{1,0,1});     // End

		if (!guardsOk) {
			System.err.println("Error: Guard patterns incorrect. Scan may be invalid.");
			return digits; // Return error array so upside-down scan can be attempted
		}
		
		// Decode left 6 digits (L-Codes)
		for (int i = 0; i < 6; i++) {
			digits[i] = matchPattern(scanPattern, 3 + (i * 7), true);
		}
		
		// Decode right 6 digits (R-Codes)
		for (int i = 0; i < 6; i++) {
			digits[i + 6] = matchPattern(scanPattern, 50 + (i * 7), false);
		}
		
		return digits;
	}
	
	//--------------------------------------------
	// Do the checksum of the digits here
	// All digits are assumed to be in range 0..9
	// Returns true if check digit is correct and false otherwise
	//--------------------------------------------
	public static boolean verifyCode(int[] digits) {
		
		//In the UPC-A system, the check digit is calculated as follows:
		//	1.Sum the digits in the odd-numbered positions (1st, 3rd, 5th, etc.) and multiply by three.
		//	2.Sum the digits in the even-numbered positions (2nd, 4th, 6th, etc.) and add to the result.
		//	3.Find the result modulo 10.
		//	4.If the result is not zero, subtract the result from ten.
		// Note that what the UPC standard calls 'odd' positions are our even indices (0, 2, 4...)
		
		int sumOddPos = digits[0] + digits[2] + digits[4] + digits[6] + digits[8] + digits[10];
		int sumEvenPos = digits[1] + digits[3] + digits[5] + digits[7] + digits[9];
		
		int total = (sumOddPos * 3) + sumEvenPos;
		int remainder = total % 10;
		
		int calculatedCheckDigit = (remainder == 0) ? 0 : (10 - remainder);
		
		return calculatedCheckDigit == digits[11];
	}
	
	//--------------------------------------------
	// The main method scans the image, decodes it,
	//   and then validates it
	//--------------------------------------------	
	public static void main(String[] args) {
	        // file name to process.
	        // Note: change this to other files for testing
	        String barcodeFileName = "barcode1.png";

	        // optionally get file name from command-line args
	        if(args.length == 1){
		    barcodeFileName = args[0];
		}
		
		// scanPattern is an array of 95 ints (0..1)
		int[] scanPattern = scanImage(barcodeFileName);
		
		if (scanPattern == null) {
		    System.out.println("Could not process image. Exiting.");
		    return;
		}


		// Display the bit pattern scanned from the image
		System.out.println("Original scan");
		for (int i=0; i<scanPattern.length; i++) {
			System.out.print(scanPattern[i]);
		}
		System.out.println(""); // the \n
				
		
		// digits is an array of 12 ints (0..9)
		int[] digits = decodeScan(scanPattern);
		
		// YOUR CODE HERE TO HANDLE UPSIDE-DOWN SCANS
		boolean scanError = false;
		for (int d : digits) {
			if (d == -1) {
				scanError = true;
				break;
			}
		}

		if (scanError) {
			System.out.println("\nInitial scan failed, trying upside-down...");
			// Reverse the order and invert the bits (0->1, 1->0)
			int[] reversedPattern = new int[95];
			for (int i = 0; i < scanPattern.length; i++) {
				reversedPattern[i] = 1 - scanPattern[scanPattern.length - 1 - i];
			}

			System.out.println("Reversed scan");
			for (int bit : reversedPattern) {
				System.out.print(bit);
			}
			System.out.println("");
			
			// Try decoding again with the new pattern
			digits = decodeScan(reversedPattern);
		}
		
		// Display the digits and check for scan errors
		scanError = false; // Reset flag to check the final result
		System.out.println("Digits");
		for (int i=0; i<12; i++) {
			System.out.print(digits[i] + " ");
			if (digits[i] == -1) {
				scanError = true;
			}
		}
		System.out.println("");
				
		if (scanError) {
			System.out.println("Scan error");
			
		} else { // Scanned in correctly - look at checksum
		
			if (verifyCode(digits)) {
				System.out.println("Passed Checksum");
			} else {
				System.out.println("Failed Checksum");
			}
		}
	}

}

