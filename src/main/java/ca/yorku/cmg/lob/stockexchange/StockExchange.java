package ca.yorku.cmg.lob.stockexchange;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import ca.yorku.cmg.lob.orderbook.Ask;
import ca.yorku.cmg.lob.orderbook.Bid;
import ca.yorku.cmg.lob.orderbook.Orderbook;
import ca.yorku.cmg.lob.orderbook.Trade;
import ca.yorku.cmg.lob.security.Security;
import ca.yorku.cmg.lob.security.SecurityList;
import ca.yorku.cmg.lob.stockexchange.events.NewsBoard;
import ca.yorku.cmg.lob.stockexchange.tradingagent.ITradingStrategy;
import ca.yorku.cmg.lob.stockexchange.tradingagent.TradingAgent;
import ca.yorku.cmg.lob.stockexchange.tradingagent.TradingAgentAggressive;
import ca.yorku.cmg.lob.stockexchange.tradingagent.TradingAgentConservative;
import ca.yorku.cmg.lob.trader.Trader;
import ca.yorku.cmg.lob.trader.TraderInstitutional;
import ca.yorku.cmg.lob.trader.TraderRetail;
import ca.yorku.cmg.lob.tradestandards.IOrder;
import ca.yorku.cmg.lob.stockexchange.events.Event;
import ca.yorku.cmg.lob.stockexchange.events.GoodNews;
import ca.yorku.cmg.lob.stockexchange.events.BadNews;

/**
 * Represents a stock exchange that manages securities, accounts, orders, and trades.
 */
public class StockExchange {

    private Orderbook book;
    private NewsBoard newsDesk;
    private SecurityList securities = new SecurityList();
    private AccountsList accounts = new AccountsList();
    private ArrayList<Trade> tradesLog = new ArrayList<>();
    private ArrayList<TradingAgent> traders = new ArrayList<>();
    private ArrayList<IOrder> log = new ArrayList<>();
    private Map<String, Integer> prices = new HashMap<>();
    private long totalFees = 0;

    public StockExchange() {
        book = new Orderbook();
        newsDesk = new NewsBoard(getSecurities());
    }

    // -----------------------------
    // Order and Price Handling
    // -----------------------------

    public void submitOrder(IOrder order, long time) {
        if (order instanceof Bid) {
            book.getBids().addOrder((Bid) order);
        } else {
            book.getAsks().addOrder((Ask) order);
        }
        log.add(order);
    }

    public int getPrice(String tkr) {
        return prices.get(tkr);
    }

    public String getLogTestSample() {
        String out = "";
        for (IOrder r : log) {
            out += String.format("[%3d  %s  %6d  %6d]",
                    r.getTrader().getID(), r.getSecurity().getTicker(), r.getPrice(), r.getQuantity());
        }
        return out;
    }

    // -----------------------------
    // File Reading
    // -----------------------------

    public void readPriceListfromFile(String filePath) {
        String line;
        String delimiter = ",";

        try (BufferedReader br = new BufferedReader(new FileReader(filePath))) {
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(delimiter);
                if (parts.length != 3) {
                    System.err.println("Invalid line format: " + line);
                    continue;
                }
                String tkr = parts[0].trim();
                try {
                    int value = Integer.parseInt(parts[2].trim());
                    prices.put(tkr, value);
                } catch (NumberFormatException e) {
                    System.err.println("Invalid number format for value: " + parts[2] + " in line: " + line);
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading the file: " + e.getMessage());
        }
    }

    public void readSecurityListfromFile(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            boolean isFirstLine = true; // Skip header

            while ((line = br.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }
                String[] parts = line.split(",", -1);
                if (parts.length >= 2) {
                    String code = parts[0].trim();
                    String description = parts[1].trim();
                    securities.addSecurity(code, description);
                } else {
                    System.err.println("Skipping malformed line: " + line);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void readAccountsListFromFile(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            boolean isFirstLine = true;

            while ((line = br.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }

                String[] parts = line.split(",", -1);
                if (parts.length >= 5) {
                    String traderTitle = parts[0].trim();
                    String traderType = parts[1].trim();
                    String accType = parts[2].trim();
                    long initBalance = Long.parseLong(parts[3].trim());
                    String tradingStyle = parts[4].trim();

                    Trader t = traderType.equals("Retail") ? new TraderRetail(traderTitle)
                            : new TraderInstitutional(traderTitle);

                    if (accType.equals("Basic")) {
                        accounts.addAccount(new AccountBasic(t, initBalance));
                    } else {
                        accounts.addAccount(new AccountPro(t, initBalance));
                    }

                    // Step 1: assign ITradingStrategy inline
                    if (tradingStyle.equals("Conservative")) {
                        TradingAgentConservative agent = new TradingAgentConservative(
                            t, this, newsDesk,
                            new ITradingStrategy() {
                                public void actOnEvent(Event e, int pos, int price) {}
                            }
                        );
                        traders.add(agent);
                    } else {
                        TradingAgentAggressive agent = new TradingAgentAggressive(
                            t, this, newsDesk,
                            new ITradingStrategy() {
                                public void actOnEvent(Event e, int pos, int price) {}
                            }
                        );
                        traders.add(agent);
                    }

                } else {
                    System.err.println("Skipping malformed line (too few attributes): " + line);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void readInitialPositionsFromFile(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            boolean isFirstLine = true;

            while ((line = br.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }

                String[] parts = line.split(",", -1);
                if (parts.length >= 3) {
                    Integer tid = Integer.valueOf(parts[0].trim());
                    String tkr = parts[1].trim();
                    Integer count = Integer.valueOf(parts[2].trim());
                    Trader trad = accounts.getTraderByID(tid);

                    if (trad == null) {
                        System.err.println("Initial Balances: Trader does not exist: " + line);
                    } else if (securities.getSecurityByTicker(tkr) == null) {
                        System.err.println("Initial Balances: Ticker not traded in this exchange: " + line);
                    } else {
                        accounts.getTraderAccount(trad).updatePosition(tkr, count);
                    }
                } else {
                    System.err.println("Skipping malformed line (too few attributes): " + line);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void processOrderFile(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            String line;
            boolean isFirstLine = true;

            while ((line = br.readLine()) != null) {
                if (isFirstLine) {
                    isFirstLine = false;
                    continue;
                }

                String[] parts = line.split(",", -1);
                if (parts.length >= 6) {
                    int traderID = Integer.valueOf(parts[0].trim());
                    String tkr = parts[1].trim();
                    String type = parts[2].trim();
                    int qty = Integer.valueOf(parts[3].trim());
                    int price = Integer.valueOf(parts[4].trim());
                    long time = Long.valueOf(parts[5].trim());

                    Trader t = accounts.getTraderByID(traderID);
                    Security sec = securities.getSecurityByTicker(tkr);

                    if (t != null && sec != null) {
                        if (type.equalsIgnoreCase("ask")) {
                            submitOrder(new Ask(t, sec, price, qty, time), time);
                        } else if (type.equalsIgnoreCase("bid")) {
                            submitOrder(new Bid(t, sec, price, qty, time), time);
                        } else {
                            System.err.println("Order type not found (skipping): " + line);
                        }
                    }
                } else {
                    System.err.println("Skipping malformed line: " + line);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // -----------------------------
    // Print Helpers
    // -----------------------------

    public String printAskTable(boolean header) {
        return book.getAsks().printAllOrders(header);
    }

    public String printBidTable(boolean header) {
        return book.getBids().printAllOrders(header);
    }

    public String printTradesLog(boolean header) {
        String output = "";
        if (header) {
            output = "[From____  To______  Tkr_  Quantity  Price__  Time____]\n";
        }
        for (Trade t : tradesLog) {
            output += t.toString();
        }
        return output;
    }

    public String printBalances(boolean header) {
        return accounts.debugPrintBalances(header);
    }

    public String printFeesCollected(boolean header) {
        if (header) {
            return String.format("            Fees Collected TOTAL: %16s",
                    String.format("$%,.2f", this.totalFees / 100.0));
        } else {
            return String.format("%16s", String.format("$%,.2f", this.totalFees / 100.0));
        }
    }

    // -----------------------------
    // Getters
    // -----------------------------

    public SecurityList getSecurities() {
        return securities;
    }

    public AccountsList getAccounts() {
        return accounts;
    }

    public ArrayList<TradingAgent> getTraders() {
        return traders;
    }

    public NewsBoard getNewsBoard() {
        return newsDesk;
    }

}